package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.item.CustomRodItem;
import com.lemonty.fishinglife.item.ModItems;
import com.lemonty.fishinglife.mixin.FishingHookAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Minigame memancing server-side (semua joran, vanilla maupun Kings Blue Rod):
// saat ikan menggigit (biting), sesi dimulai dengan catchProgress & lineTension.
// Menahan klik kanan (client melaporkan lewat FishingReelPayload) menaikkan
// keduanya; melepas menurunkan keduanya (tension turun lebih cepat). Tension
// penuh = senar putus; progress penuh = ikan didapat lewat retrieve vanilla
// (loot tabel kustom + XP vanilla), lihat FishingHookMinigameMixin
// untuk pembekuan jendela gigitan & pencegahan retrieve prematur.
// Shift (sneak) membatalkan sesi tanpa memutus senar.
public final class FishingMinigameManager {
	private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	// Jendela segar laporan reeling dari client (tick); lewat ini dianggap lepas.
	private static final long REEL_FRESH_TICKS = 10L;
	// Nilai nibble beku: catchingFish mengurangi 1/tick, tidak pernah 0 selama sesi.
	private static final int FROZEN_NIBBLE = 30;
	// Batas keras sesi: 60 detik. Tanpa ini sesi yang ditinggal pemain (lepas
	// klik kanan selamanya) membekukan gigitan & memblokir retrieve vanilla
	// tanpa jalan keluar selain sneak/ganti joran.
	private static final long SESSION_TIMEOUT_TICKS = 1200L;
	// Dibiarkan tanpa reeling 15 detik = sesi menyerah & gigitan dilepas.
	private static final long IDLE_TIMEOUT_TICKS = 300L;

	private enum Difficulty {
		// Ditimbang ulang (build-252 lama mustahil: tension selalu penuh sebelum
		// progress 100 saat ditahan terus). Sekarang: COMMON bisa menang dengan
		// ditahan penuh; STRONG menang tipis bila ditahan / aman bila dipulsa;
		// RARE tetap menuntut pulsa lepas-tahan (tension turun cepat saat lepas).
		COMMON(0.85f, 0.55f, 0.15f, 1.10f, 56, 35.0f, 65.0f),
		STRONG(0.70f, 0.80f, 0.20f, 1.30f, 44, 42.0f, 58.0f),
		RARE(0.65f, 1.05f, 0.25f, 1.60f, 36, 46.0f, 54.0f),
		// Legendaris v0.4 (bos): progress lambat, tension naik cepat,
		// zona timing sempit & marker cepat — menuntut pulsa presisi.
		LEGENDARY(0.55f, 1.15f, 0.28f, 1.70f, 28, 47.0f, 53.0f);

		// [progressReel, tensionReel, progressIdle, tensionIdle]
		final float progressReel;
		final float tensionReel;
		final float progressIdle;
		final float tensionIdle;
		// Timing bar: periode marker bolak-balik (tick) + zona sempurna 0–100.
		final int timingPeriod;
		final float zoneMin;
		final float zoneMax;

		Difficulty(float progressReel, float tensionReel, float progressIdle, float tensionIdle,
				int timingPeriod, float zoneMin, float zoneMax) {
			this.progressReel = progressReel;
			this.tensionReel = tensionReel;
			this.progressIdle = progressIdle;
			this.tensionIdle = tensionIdle;
			this.timingPeriod = timingPeriod;
			this.zoneMin = zoneMin;
			this.zoneMax = zoneMax;
		}
	}

	private static final class Session {
		enum Phase { WAITING, HOOKSET, FIGHT, LANDING }
		enum FishState { CALM, RUN, JUMP }

		final FishingHook hook;
		final InteractionHand hand;
		Difficulty difficulty; // di-roll ulang saat gigitan (fase WAITING->HOOKSET)
		final long startTick;
		// Tier umpan yang dipakai untuk lemparan ini (0=tanpa,1=cacing,2=udang,3=emas).
		final int baitTier;
		// Spot v0.3: tipe bioma & kualitas di posisi kail saat gigitan mulai.
		final FishingSpot.Type spotType;
		final FishingSpot.Quality spotQuality;
		// Level joran saat sesi dimulai: menentukan tier ikan yang bisa muncul.
		final int rodLevel;
		final FishingMechanicsConfig.RodGear gear;
		Phase phase = Phase.WAITING;
		FishConfig.SpeciesDef chosen = null;
		int chosenLengthCm = 0;
		double chosenWeightKg = 0.0D;
		double stamina = 0.0D;
		double maxStamina = 1.0D;
		double distance01 = 1.0D;
		double drag01 = 0.5D;
		double tensionAbs = 10.0D;
		long fightTicks = 0L;
		long waitingStartTick = 0L;
		long hooksetStartTick = 0L;
		long hooksetDeadlineTick = 0L;
		long hooksetWindowTicks = 12L;
		long landingDeadlineTick = 0L;
		FishState fishState = FishState.CALM;
		long stateTicksLeft = 40L;
		int breakTicks = 0;
		float activity = 0.5f;
		long nextNibbleTick = 0L;
		int nibblesLeft = 0;
		int bobberState = 0;
		boolean landingRetryUsed = false;
		volatile boolean landingPressed = false;
		boolean prevReeling = false;
		float progress;
		float tension;
		volatile boolean reeling;
		volatile long lastReelTick = Long.MIN_VALUE / 2;
		boolean wasSneaking;
		long idleTicks;

		Session(FishingHook hook, InteractionHand hand, Difficulty difficulty, float progress, float tension,
				long startTick, int baitTier, FishingSpot.Type spotType, FishingSpot.Quality spotQuality,
				int rodLevel) {
			this.hook = hook;
			this.hand = hand;
			this.difficulty = difficulty;
			this.progress = progress;
			this.tension = tension;
			this.startTick = startTick;
			this.baitTier = baitTier;
			this.spotType = spotType;
			this.spotQuality = spotQuality;
			this.rodLevel = rodLevel;
			this.gear = FishingMechanicsConfig.gearForLevel(rodLevel);
			this.waitingStartTick = startTick;
		}

		// Posisi marker timing 0–100: bolak-balik sin-like (segitiga) per periode.
		float timingPos(final long tick) {
			long period = difficulty.timingPeriod;
			long elapsed = Math.max(0L, tick - startTick);
			long phase = elapsed % (2L * period);
			float t = phase < period ? (float) phase / (float) period : 2.0f - (float) phase / (float) period;
			return t * 100.0f;
		}

		// Lebar zona: umpan melebarkan; spot GREAT +4 poin, spot POOR menyempit 3 poin.
		float spotZoneAdjust() {
			return switch (spotQuality) {
				case GREAT -> 4.0f;
				case POOR -> -3.0f;
				default -> 0.0f;
			};
		}

		float zoneMin() {
			return Math.max(0.0f, difficulty.zoneMin - baitTier * 2.0f - spotZoneAdjust());
		}

		float zoneMax() {
			return Math.min(100.0f, difficulty.zoneMax + baitTier * 2.0f + spotZoneAdjust());
		}

		boolean inZone(final long tick) {
			float pos = timingPos(tick);
			return pos >= zoneMin() && pos <= zoneMax();
		}
	}

	// Umpan untuk lemparan berikutnya per pemain (didaftarkan CustomRodItem
	// saat melempar; dikonsumsi saat sesi minigame dimulai).
	private static final Map<UUID, Integer> PENDING_BAIT = new HashMap<>();

	public static void offerBait(final UUID playerId, final int baitTier) {
		if (baitTier > 0) {
			PENDING_BAIT.put(playerId, baitTier);
		}
	}

	// Snapshot sebelum retrieve sukses: selisih inventaris + item entity baru
	// di tanah pada tick berikutnya dipakai mencatat tangkapan ke jurnal.
	private static final class PendingCatch {
		final Map<net.minecraft.world.item.Item, Integer> invBefore = new HashMap<>();
		final Set<UUID> entitiesBefore = new HashSet<>();
		final long dueTick;
		// Pengali ukuran & bonus peluang shiny dari kualitas spot sesi (v0.3).
		float sizeMult = 1.0f;
		float shinyBonus = 0.0f;
		// Sesi bos legendaris v0.4: dicatat terpisah di jurnal & turnamen.
		boolean legendary = false;
		// Level joran sesi tangkapan (konteks pencatatan).
		int rodLevel = 1;

		String chosenSpeciesId = null;
		int baseLengthCm = 0;
		long fightTicks = 0L;
		PendingCatch(final long dueTick) {
			this.dueTick = dueTick;
		}
	}

	private static final Map<UUID, PendingCatch> PENDING_CATCHES = new HashMap<>();

	private FishingMinigameManager() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(FishingSyncPayload.TYPE, FishingSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FishingCatchPayload.TYPE, FishingCatchPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FishingJournalPayload.TYPE, FishingJournalPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FishingReelPayload.TYPE, FishingReelPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FishingCastPayload.TYPE, FishingCastPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(FishingCastPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			MinecraftServer server = player.level().getServer();
			if (server == null) {
				return;
			}
			server.execute(() -> CustomRodItem.chargedCast(player, payload.power(), payload.accuracy()));
		});
		ServerPlayNetworking.registerGlobalReceiver(FishingReelPayload.TYPE, (payload, context) -> {
			// Receiver jalan di thread network: mutasi sesi harus di server thread
			// (yang mengiterasi SESSIONS tiap tick), bukan balapan di HashMap.
			ServerPlayer player = context.player();
			MinecraftServer server = player.level().getServer();
			if (server == null) {
				return;
			}
			server.execute(() -> {
				Session session = SESSIONS.get(player.getUUID());
				if (session == null) {
					return;
				}
				session.reeling = payload.reeling();
							session.drag01 = Math.max(0.0D, Math.min(1.0D, payload.drag()));
							if (payload.landingPressed()) {
								session.landingPressed = true;
							}
				if (payload.reeling()) {
					session.lastReelTick = server.getTickCount();
				}
			});
		});
		ServerTickEvents.END_SERVER_TICK.register(FishingMinigameManager::onServerTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SESSIONS.remove(handler.player.getUUID());
			PENDING_BAIT.remove(handler.player.getUUID());
			PENDING_CATCHES.remove(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SESSIONS.clear();
			PENDING_BAIT.clear();
			PENDING_CATCHES.clear();
		});
	}

	// Dipakai FishingHookMinigameMixin: true bila kail ini sedang dalam sesi.
	public static boolean isHookInSession(FishingHook hook) {
		for (Session session : SESSIONS.values()) {
			if (session.hook == hook) {
				return true;
			}
		}
		return false;
	}

	// Dipakai mixin tick: bekukan jendela gigitan vanilla selama sesi aktif.
	public static void freezeHook(FishingHook hook) {
		if (!isHookInSession(hook)) {
			return;
		}
		FishingHookAccessor accessor = (FishingHookAccessor) hook;
		accessor.fishinglife$setNibble(FROZEN_NIBBLE);
		accessor.fishinglife$setBiting(true);
	}

	// Lepaskan pembekuan gigitan setelah sesi berakhir tanpa hasil: nibble=1
	// membuat catchingFish vanilla menyelesaikan kedaluwarsa pada tick
	// berikutnya (nibble 1->0 men-set DATA_BITING=false + reset timer), jadi
	// kail tidak macet "sedang digigit" selamanya dan pemain bisa me-retrieve
	// biasa. Jangan dipanggil di jalur sukses (butuh nibble>0 untuk loot).
	public static void unfreezeHook(FishingHook hook) {
		FishingHookAccessor accessor = (FishingHookAccessor) hook;
		accessor.fishinglife$setNibble(1);
		accessor.fishinglife$setBiting(false);
	}

	// Cipratan air di posisi kail (gigitan mulai & ikan terangkat). Server-side
	// supaya terlihat semua pemain yang men-tracking kail.
	private static void splashAt(ServerPlayer player, FishingHook hook, int count, double spread) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		serverLevel.sendParticles(ParticleTypes.SPLASH,
			hook.getX(), hook.getY() + 0.1D, hook.getZ(), count,
			spread, 0.15D, spread, 0.05D);
		serverLevel.sendParticles(ParticleTypes.BUBBLE,
			hook.getX(), hook.getY(), hook.getZ(), count / 2,
			spread * 0.7D, 0.1D, spread * 0.7D, 0.02D);
	}

	// Akhiri sesi pemain tanpa efek (dipakai bila ada yang perlu membersihkan).
	public static void reset(Player player) {
		Session removed = SESSIONS.remove(player.getUUID());
		if (removed != null && player instanceof ServerPlayer serverPlayer) {
			sync(serverPlayer, removed, false);
			if (removed.hook != null && !removed.hook.isRemoved() && player.fishing == removed.hook) {
				unfreezeHook(removed.hook);
			}
		}
	}

	private static void onServerTick(MinecraftServer server) {
		long tick = server.getTickCount();
		processPendingCatches(server, tick);
		boolean enabled = true;
		boolean showHud = tick % 2L == 0L;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Session session = SESSIONS.get(player.getUUID());
			if (!enabled) {
				if (session != null) {
					endSession(player);
				}
				continue;
			}
			FishingHook hook = player.fishing;
			if (session == null) {
				// Sneak saat memancing (umum di tepi air) tidak memulai sesi —
				// dulu sesi dibuat lalu langsung dibatalkan sneak di tick sama.
				if (hook != null && !hook.isRemoved() && hook.isInWater() && player.isAlive()
						&& !player.isSpectator() && !player.isShiftKeyDown()
						) {
					InteractionHand hand = rodHand(player);
					if (hand != null) {
						Integer pendingBait = PENDING_BAIT.remove(player.getUUID());
						int baitTier = pendingBait == null ? 0 : pendingBait;
						// Spot v0.4: dari perahu di laut = laut dalam (DEEP_SEA).
						boolean inBoat = player.getVehicle() instanceof AbstractBoat;
						FishingSpot.Spot spot = player.level() instanceof ServerLevel serverLevel
								? FishingSpot.detect(serverLevel, hook.blockPosition(), inBoat)
								: new FishingSpot.Spot(FishingSpot.Type.LAKE, FishingSpot.Quality.POOR, 0);
						session = new Session(hook, hand, Difficulty.COMMON,
							30.0F,
							10.0F, tick, baitTier, spot.type(), spot.quality(),
							CustomRodItem.rodLevelOf(player.getItemInHand(hand)));
						session.wasSneaking = player.isShiftKeyDown();
						session.activity = (player.level() instanceof ServerLevel slActivity)
								? FishingSpot.activity(spot, slActivity, hook.blockPosition(), baitTier) : 0.5f;
						session.waitingStartTick = tick;
						session.nibblesLeft = 1 + player.level().getRandom().nextInt(3);
						session.nextNibbleTick = tick + 40L + player.level().getRandom().nextInt(60);
						SESSIONS.put(player.getUUID(), session);
						((FishingHookAccessor) hook).fishinglife$setTimeUntilHooked(100000);
						splashAt(player, hook, 10, 0.25D);
						player.sendOverlayMessage(Component.translatable("spot.fishing_life.info",
								Component.translatable(spot.type().langKey()),
								Component.translatable(spot.quality().langKey()))
							.withStyle(ChatFormatting.AQUA));
						if (session.difficulty == Difficulty.LEGENDARY) {
							player.sendOverlayMessage(Component.translatable(
									"message.fishing_life.fishing.legendary_bite")
								.withStyle(ChatFormatting.GOLD));
						}
						sync(player, session, true);
					}
				}
				continue;
			}
			// Validasi sesi: kail masih milik pemain, di air, joran masih di tangan.
			if (hook != session.hook || hook == null || hook.isRemoved() || !hook.isInWater()
					|| player.isDeadOrDying() || !rodInHand(player, session.hand)) {
				endSession(player);
				continue;
			}
			// Sneak = batalkan sesi, hanya pada transisi tekan (bukan tiap tick
			// selama shift ditahan, yang dulu membuat sesi berkedip berulang).
			boolean sneakingNow = player.isShiftKeyDown();
			if (sneakingNow && !session.wasSneaking && (session.phase == Session.Phase.WAITING || session.phase == Session.Phase.HOOKSET)) {
				endSession(player);
				player.sendOverlayMessage(Component.translatable(
						"message.fishing_life.fishing.cancelled").withStyle(ChatFormatting.GRAY));
				sendFailCard(player, "message.fishing_life.fishing.cancelled");
				continue;
			}
			session.wasSneaking = sneakingNow;
			boolean reeling = session.reeling && tick - session.lastReelTick <= REEL_FRESH_TICKS;
			// Anti soft-lock: sesi kedaluwarsa / dibiarkan idle terlalu lama
			// diakhiri dan gigitan dilepas agar kail kembali normal.
			if (session.phase == Session.Phase.WAITING && tick - session.waitingStartTick > 2400L) {
				endSession(player);
				continue;
			}
			if (reeling) {
				session.idleTicks = 0L;
			} else if (session.phase == Session.Phase.FIGHT && ++session.idleTicks > IDLE_TIMEOUT_TICKS) {
				endSession(player);
				continue;
			}
			tickPhase(player, session, tick, reeling);
			if (SESSIONS.get(player.getUUID()) == session) {
				if (session.phase != Session.Phase.WAITING) {
					freezeHook(session.hook);
				}
				if (showHud) {
					sync(player, session, true);
				}
			}
		}
		// Sapu sesi pemain yang sudah tidak ada di daftar (mis. keluar tanpa DISCONNECT terdaftar).
		Iterator<UUID> it = SESSIONS.keySet().iterator();
		while (it.hasNext()) {
			UUID id = it.next();
			boolean present = false;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.getUUID().equals(id)) {
					present = true;
					break;
				}
			}
			if (!present) {
				it.remove();
			}
		}
	}

	private static float clamp100(float value) {
		return Math.max(0.0f, Math.min(100.0f, value));
	}

	// Snapshot inventaris ikan + item entity di sekitar sebelum retrieve,
	// untuk pencatatan jurnal pada tick berikutnya (processPendingCatches).
	private static PendingCatch snapshotCatch(final ServerPlayer player) {
		long dueTick = player.level().getServer() != null
				? player.level().getServer().getTickCount() + 2L : Long.MAX_VALUE;
		PendingCatch pending = new PendingCatch(dueTick);
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack invStack = player.getInventory().getItem(i);
			if (!invStack.isEmpty() && ModItems.FISH_RAW.contains(invStack.getItem())) {
				pending.invBefore.merge(invStack.getItem(), invStack.getCount(), Integer::sum);
			}
		}
		for (ItemEntity entity : player.level().getEntitiesOfClass(ItemEntity.class,
				player.getBoundingBox().inflate(6.0D))) {
			pending.entitiesBefore.add(entity.getUUID());
		}
		return pending;
	}

	private static void processPendingCatches(final MinecraftServer server, final long tick) {
		if (PENDING_CATCHES.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, PendingCatch>> it = PENDING_CATCHES.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, PendingCatch> entry = it.next();
			if (tick < entry.getValue().dueTick) {
				continue;
			}
			it.remove();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
				continue;
			}
			Map<net.minecraft.world.item.Item, Integer> gained = new HashMap<>(entry.getValue().invBefore);
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				ItemStack invStack = player.getInventory().getItem(i);
				if (!invStack.isEmpty() && ModItems.FISH_RAW.contains(invStack.getItem())) {
					gained.merge(invStack.getItem(), -invStack.getCount(), Integer::sum);
				}
			}
			for (ItemEntity entity : serverLevel.getEntitiesOfClass(ItemEntity.class,
					player.getBoundingBox().inflate(6.0D))) {
				if (!entry.getValue().entitiesBefore.contains(entity.getUUID())) {
					ItemStack dropped = entity.getItem();
					if (!dropped.isEmpty() && ModItems.FISH_RAW.contains(dropped.getItem())) {
						// Tanda negatif: amount = -gained di bawah.
						gained.merge(dropped.getItem(), -dropped.getCount(), Integer::sum);
					}
				}
			}
			FishingCollectionState state = FishingCollectionState.obtain(serverLevel);
			// Ikan legendaris tier 6 yang tertangkap sesi ini (untuk pesan bos).
			Component lastT6Name = null;
			int lastT6Length = 0;
						boolean chosenConsumed = false;
			for (Map.Entry<net.minecraft.world.item.Item, Integer> gain : gained.entrySet()) {
				int amount = -gain.getValue();
				if (amount <= 0) {
					continue;
				}
				String speciesId = ModItems.speciesIdOf(gain.getKey());
				if (speciesId == null) {
					continue;
				}
				FishConfig.SpeciesDef def = FishConfig.byId(speciesId);
				if (def == null) {
					LOGGER.warn("Pending catch ikan tak dikenal, dilewati: {}", speciesId);
					continue;
				}
				RandomSource random = serverLevel.getRandom();
				Component fishName = Component.translatable("item.fishing_life.raw_" + speciesId);
				for (int i = 0; i < amount; i++) {
					// Panjang dulu (cm, mengikuti rentang ukuran spesies), lalu berat
					// diturunkan dari panjang itu: w = (L/k)^3. Pengali spot & shiny
					// memperpanjang ikan, sehingga beratnya ikut membesar.
					int lengthCm;
						if (!chosenConsumed && entry.getValue().chosenSpeciesId != null
								&& entry.getValue().chosenSpeciesId.equals(speciesId) && entry.getValue().baseLengthCm > 0) {
							lengthCm = entry.getValue().baseLengthCm;
							chosenConsumed = true;
						} else {
							lengthCm = FishConfig.rollLengthCm(def, random);
							lengthCm = Math.max(1, Math.round(lengthCm * entry.getValue().sizeMult));
						}
					boolean shiny = random.nextFloat() < 0.015f + entry.getValue().shinyBonus;
					if (shiny) {
						lengthCm = Math.max(1, Math.round(lengthCm * (1.5f + random.nextFloat() * 0.5f)));
					}
					double weightKg = FishConfig.weightFromLengthCm(def, lengthCm);
					FishConfig.SizeCategory category = FishConfig.sizeCategoryFromLength(def, lengthCm);
					int price = FishConfig.price(def, weightKg, category);
					int prevBestG = state.bestWeightG(player.getUUID(), speciesId);
					boolean newRecord = (int) Math.round(weightKg * 1000.0D) > prevBestG;
					state.recordCatch(player.getUUID(), speciesId, weightKg, lengthCm, 1, shiny);
					FishingTournamentManager.addPoints(player, lengthCm, shiny);
					player.sendOverlayMessage(Component.translatable(
						"message.fishing_life.fishing.caught",
						fishName, def.tier(), FishConfig.formatWeight(weightKg), lengthCm,
						Component.translatable(category.langKey()), price, String.format(java.util.Locale.ROOT, "%.1f", entry.getValue().fightTicks / 20.0))
						.withStyle(ChatFormatting.GREEN));
					// Kartu hasil HUD (hanya tangkapan utama sesi: jumlah 1 per ikan;
					// tangkapan ekstra vanilla/bioma ikut tampil sebagai kartu terakhir).
					ServerPlayNetworking.send(player, FishingCatchPayload.caught(speciesId, def.tier(), weightKg,
							lengthCm, category.langKey(), price, entry.getValue().fightTicks / 20.0f, shiny,
							def.tier() == 6, newRecord));
					if (shiny) {
						player.sendOverlayMessage(Component.translatable(
							"message.fishing_life.fishing.shiny",
							gain.getKey().getDefaultInstance().getHoverName())
							.withStyle(ChatFormatting.GOLD));
					}
					if (def.tier() == 6) {
						state.recordLegendary(player.getUUID(), lengthCm);
						lastT6Name = fishName;
						lastT6Length = lengthCm;
					}
				}
			}
			// Sesi bos legendaris: poin turnamen besar + pesan khusus. Ikan tier 6
			// yang dijatuhkan sudah dicatat di loop tangkapan di atas.
			if (entry.getValue().legendary) {
				FishingTournamentManager.addLegendaryPoints(player);
				if (lastT6Name == null) {
					lastT6Name = Component.translatable("item.fishing_life.raw_great_white_shark");
					lastT6Length = FishConfig.rollLengthCm(FishConfig.byId("great_white_shark"),
						serverLevel.getRandom());
				}
				player.sendOverlayMessage(Component.translatable(
					"message.fishing_life.fishing.legendary_caught",
					lastT6Name, lastT6Length).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	// Bonus cuaca/waktu saat tangkapan berhasil: hujan memberi ikan kecil
	// ekstra & kadang koin tembaga; malam memberi lele/sidat ekstra & kadang
	// koin perak. Dijatuhkan di kaki pemain (tercatat jurnal bila ikan).
	private static void weatherBonus(final ServerPlayer player, final FishingHook hook) {
		RandomSource random = player.level().getRandom();
		boolean raining = player.level().isRainingAt(hook.blockPosition());
		long timeOfDay = (player.level() instanceof ServerLevel sl
				? sl.getOverworldClockTime() : player.level().getGameTime()) % 24000L;
		boolean night = timeOfDay >= 13000L && timeOfDay < 23000L;
		if (raining) {
			if (random.nextFloat() < 0.25f) {
				FishConfig.SpeciesDef def = FishConfig.pickTier(random, 1);
				player.drop(new ItemStack(ModItems.rawItem(def.id())), false);
			}
			if (random.nextFloat() < (player.level().isThundering() ? 0.20f : 0.08f)) {
				player.drop(new ItemStack(ModItems.COIN_COPPER), false);
			}
		}
		if (night) {
			if (random.nextFloat() < 0.20f) {
				FishConfig.SpeciesDef def = FishConfig.pickTier(random, 1);
				player.drop(new ItemStack(ModItems.rawItem(def.id())), false);
			}
			if (random.nextFloat() < 0.05f) {
				player.drop(new ItemStack(ModItems.COIN_SILVER), false);
			}
		}
	}

	// Harta karun laut dalam: hati laut sangat jarang, sisanya berbobot.
	private static ItemStack deepSeaTreasure(final RandomSource random) {
		float roll = random.nextFloat();
		if (roll < 0.05f) {
			return new ItemStack(Items.HEART_OF_THE_SEA);
		}
		if (roll < 0.20f) {
			return new ItemStack(Items.NAUTILUS_SHELL);
		}
		if (roll < 0.40f) {
			return new ItemStack(Items.PRISMARINE_SHARD, 3);
		}
		if (roll < 0.70f) {
			return new ItemStack(ModItems.COIN_EMERALD);
		}
		return new ItemStack(ModItems.COIN_GOLD, 2);
	}


	private static void tickPhase(final ServerPlayer player, final Session session, final long tick, final boolean reeling) {
		switch (session.phase) {
			case WAITING -> tickWaiting(player, session, tick);
			case HOOKSET -> tickHookset(player, session, tick, reeling);
			case FIGHT -> tickFight(player, session, tick, reeling);
			case LANDING -> tickLanding(player, session, tick);
		}
		session.prevReeling = reeling;
	}

	private static void tickWaiting(final ServerPlayer player, final Session session, final long tick) {
		FishingMechanicsConfig.Settings cfg = FishingMechanicsConfig.settings();
		RandomSource random = player.level().getRandom();
		FishingHookAccessor accessor = (FishingHookAccessor) session.hook;
		accessor.fishinglife$setTimeUntilHooked(100000);
		session.bobberState = 0;
		if (session.nibblesLeft > 0 && tick >= session.nextNibbleTick) {
			session.nibblesLeft--;
			session.bobberState = 1;
			accessor.fishinglife$setNibble(6);
			splashAt(player, session.hook, 4, 0.15D);
			session.nextNibbleTick = tick + 60L + random.nextInt(120);
		}
		if (tick - session.waitingStartTick >= 1200L) {
			if (random.nextFloat() < cfg.baitOffChance()) {
				endSession(player);
				player.sendOverlayMessage(Component.translatable(
					"message.fishing_life.fishing.bait_lost").withStyle(ChatFormatting.GRAY));
				return;
			}
			session.waitingStartTick = tick;
			session.nibblesLeft = 1 + random.nextInt(3);
			session.nextNibbleTick = tick + 40L + random.nextInt(60);
		}
		float biteChance = session.activity * (float) cfg.biteBaseChancePerTick();
		if (random.nextFloat() < biteChance) {
			startBite(player, session, tick);
		}
	}

	private static void startBite(final ServerPlayer player, final Session session, final long tick) {
		RandomSource random = player.level().getRandom();
		FishingSpot.Spot spot = new FishingSpot.Spot(session.spotType, session.spotQuality, 0);
		session.difficulty = rollDifficulty(player, session.hook, session.baitTier, spot);
		if (session.difficulty == Difficulty.LEGENDARY) {
			session.chosen = FishConfig.pickTier(random, 6);
			player.sendOverlayMessage(Component.translatable(
				"message.fishing_life.fishing.legendary_bite").withStyle(ChatFormatting.GOLD));
		} else {
			session.chosen = FishConfig.pick(random, session.rodLevel,
					FishingSpot.locationTags(session.spotType));
		}
		if (session.chosen == null) {
			return;
		}
		float sizeMult = FishingSpot.sizeMult(session.spotQuality);
		session.chosenLengthCm = Math.max(1, Math.round(
				FishConfig.rollLengthCm(session.chosen, random) * sizeMult));
		session.chosenWeightKg = FishConfig.weightFromLengthCm(session.chosen, session.chosenLengthCm);
		session.phase = Session.Phase.HOOKSET;
		session.bobberState = 2;
		session.hooksetStartTick = tick;
		session.hooksetWindowTicks = Math.max(5L,
				Math.round(FishingMechanicsConfig.hooksetWindowSec(session.chosen.tier()) * 20.0D));
		session.hooksetDeadlineTick = tick + session.hooksetWindowTicks;
		((FishingHookAccessor) session.hook).fishinglife$setNibble(14);
		splashAt(player, session.hook, 8, 0.3D);
		player.level().playSound(null, session.hook.getX(), session.hook.getY(), session.hook.getZ(),
				SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.6f, 1.2f);
	}

	private static void tickHookset(final ServerPlayer player, final Session session, final long tick, final boolean reeling) {
		boolean pressed = reeling && !session.prevReeling;
		if (pressed && tick <= session.hooksetDeadlineTick) {
			double frac = session.hooksetWindowTicks > 0
					? (double) (tick - session.hooksetStartTick) / (double) session.hooksetWindowTicks : 0.0D;
			boolean perfect = frac >= 0.4D && frac <= 0.6D;
			startFight(player, session, tick, perfect);
			if (perfect) {
				player.sendOverlayMessage(Component.translatable(
					"message.fishing_life.fishing.perfect_hook").withStyle(ChatFormatting.GOLD));
			}
			return;
		}
		if (tick > session.hooksetDeadlineTick) {
			escapeFish(player, session, "message.fishing_life.fishing.escaped", "message.fishing_life.fishing.fail_hookset_missed");
		}
	}

	private static void startFight(final ServerPlayer player, final Session session, final long tick, final boolean perfect) {
		RandomSource random = player.level().getRandom();
		int tier = session.chosen != null ? session.chosen.tier() : 1;
		double weightRatio = session.chosen != null && session.chosen.maxKg() > 0
				? session.chosenWeightKg / session.chosen.maxKg() : 0.0D;
		session.maxStamina = FishingMechanicsConfig.staminaMax(tier, weightRatio);
		session.stamina = session.maxStamina;
		session.distance01 = 0.85D;
		session.tensionAbs = session.gear.maxLineTension() * (perfect ? 0.18D : 0.35D);
		session.phase = Session.Phase.FIGHT;
		session.fightTicks = 0L;
		session.breakTicks = 0;
		session.fishState = Session.FishState.CALM;
		session.stateTicksLeft = 40L + random.nextInt(40);
		session.bobberState = 0;
		session.tension = (float) (session.tensionAbs / session.gear.maxLineTension() * 100.0D);
	}

	private static int fishStateMult(final Session session) {
		return switch (session.fishState) {
			case CALM -> 1;
			case RUN -> 2;
			case JUMP -> 3;
		};
	}

	private static void nextFishState(final Session session, final RandomSource random) {
		FishingMechanicsConfig.Settings cfg = FishingMechanicsConfig.settings();
		int tier = session.chosen != null ? session.chosen.tier() : 1;
		double weightRatio = session.chosen != null && session.chosen.maxKg() > 0
				? session.chosenWeightKg / session.chosen.maxKg() : 0.0D;
		if (session.fishState != Session.FishState.CALM) {
			session.fishState = Session.FishState.CALM;
			session.stateTicksLeft = 40L + random.nextInt(60);
			return;
		}
		if (session.chosen != null && weightRatio > cfg.jumpWeightThreshold()
				&& random.nextFloat() < cfg.jumpProb()) {
			session.fishState = Session.FishState.JUMP;
			session.stateTicksLeft = 15L + random.nextInt(16);
			return;
		}
		if (random.nextFloat() < FishingMechanicsConfig.runProb(tier)) {
			double durSec = cfg.runDurationMinSec() + random.nextDouble()
					* Math.max(0.0D, cfg.runDurationMaxSec() - cfg.runDurationMinSec());
			durSec *= 0.7D + weightRatio * 0.6D;
			session.fishState = Session.FishState.RUN;
			session.stateTicksLeft = Math.max(10L, Math.round(durSec * 20.0D));
			return;
		}
		session.fishState = Session.FishState.CALM;
		session.stateTicksLeft = 40L + random.nextInt(60);
	}

	private static void tickFight(final ServerPlayer player, final Session session, final long tick, final boolean reeling) {
		FishingMechanicsConfig.Settings cfg = FishingMechanicsConfig.settings();
		FishingMechanicsConfig.RodGear gear = session.gear;
		RandomSource random = player.level().getRandom();
		session.fightTicks++;
		int tier = session.chosen != null ? session.chosen.tier() : 1;
		double weightRatio = session.chosen != null && session.chosen.maxKg() > 0
				? session.chosenWeightKg / session.chosen.maxKg() : 0.0D;
		session.stateTicksLeft--;
		if (session.stateTicksLeft <= 0) {
			nextFishState(session, random);
		}
		double pullPerSec = (14.0D + tier * 5.0D) * (0.6D + weightRatio) * fishStateMult(session);
		double maxTension = gear.maxLineTension();
		if (reeling) {
			double delta = (pullPerSec * 0.55D - session.drag01 * 55.0D * gear.dragStrength() * cfg.dragForce()) / 20.0D;
			session.tensionAbs += delta;
			double distDelta = 0.004D * gear.reelSpeed() * cfg.reelForce() * (1.0D - session.drag01 * 0.55D)
					* (session.fishState == Session.FishState.RUN ? 0.35D : 1.0D);
			if (session.stamina > 0) {
				session.distance01 = Math.max(0.34D, session.distance01 - distDelta);
			} else {
				session.distance01 = Math.max(0.0D, session.distance01 - distDelta * 2.0D);
			}
			if (session.tensionAbs < cfg.tensionWarning() * maxTension) {
				double drainTicks = 24.0D + tier * 3.0D;
				session.stamina -= session.maxStamina / drainTicks / 20.0D;
			}
			if (session.fishState == Session.FishState.RUN) {
				session.stamina -= session.maxStamina * 0.001D;
			}
		} else {
			session.tensionAbs -= (session.drag01 * 35.0D * gear.dragStrength() * cfg.dragForce() + 8.0D) / 20.0D;
			session.distance01 = Math.min(1.0D, session.distance01
					+ (session.fishState == Session.FishState.RUN ? 0.006D : 0.002D) * (1.0D + weightRatio));
		}
		session.tensionAbs = Math.max(0.0D, Math.min(maxTension * 1.15D, session.tensionAbs));
		session.tension = (float) (session.tensionAbs / maxTension * 100.0D);
		if (session.tensionAbs >= maxTension) {
			session.breakTicks++;
		} else {
			session.breakTicks = Math.max(0, session.breakTicks - 2);
		}
		if (session.breakTicks > Math.round(cfg.breakGraceSec() * 20.0D)) {
			snapLine(player, session);
			return;
		}
		if (session.tensionAbs > 0.9D * maxTension && random.nextFloat() < cfg.slipChanceHighTension()) {
			escapeFish(player, session, "message.fishing_life.fishing.escaped", "message.fishing_life.fishing.fail_slipped");
			return;
		}
		if (session.fightTicks > Math.round(FishingMechanicsConfig.fightTimeoutSec(tier) * 20.0D)) {
			escapeFish(player, session, "message.fishing_life.fishing.escaped", "message.fishing_life.fishing.fail_timeout");
			return;
		}
		if (session.distance01 >= 1.0D) {
			escapeFish(player, session, "message.fishing_life.fishing.escaped", "message.fishing_life.fishing.fail_escaped_far");
			return;
		}
		if (session.stamina <= 0.0D) {
			session.stamina = 0.0D;
			if (session.distance01 <= 0.30D) {
				startLanding(player, session, tick);
			}
		}
	}

	private static void startLanding(final ServerPlayer player, final Session session, final long tick) {
		FishingMechanicsConfig.Settings cfg = FishingMechanicsConfig.settings();
		session.phase = Session.Phase.LANDING;
		session.landingDeadlineTick = tick + Math.max(5L, Math.round(cfg.landingWindowSec() * 20.0D));
		session.landingRetryUsed = false;
		session.landingPressed = false;
		player.sendOverlayMessage(Component.translatable(
			"hud.fishing_life.fishing.landing", Component.literal("X")).withStyle(ChatFormatting.GOLD));
	}

	private static boolean hasLandingNet(final ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(ModItems.LANDING_NET)) {
				return true;
			}
		}
		return false;
	}

	private static void tickLanding(final ServerPlayer player, final Session session, final long tick) {
		FishingMechanicsConfig.Settings cfg = FishingMechanicsConfig.settings();
		int tier = session.chosen != null ? session.chosen.tier() : 1;
		if (tier >= cfg.landingNetTier() && !hasLandingNet(player)) {
			player.sendOverlayMessage(Component.translatable(
				"message.fishing_life.fishing.landing_net_required").withStyle(ChatFormatting.RED));
			escapeFish(player, session, "message.fishing_life.fishing.landing_escaped", "message.fishing_life.fishing.landing_net_required");
			return;
		}
		if (session.landingPressed) {
			session.landingPressed = false;
			succeed(player, session);
			return;
		}
		if (tick > session.landingDeadlineTick) {
			session.landingPressed = false;
			RandomSource random = player.level().getRandom();
			if (!session.landingRetryUsed && random.nextFloat() >= cfg.landingEscapeChance()) {
				session.landingRetryUsed = true;
				session.landingDeadlineTick = tick + Math.max(5L, Math.round(cfg.landingWindowSec() * 20.0D));
				return;
			}
			escapeFish(player, session, "message.fishing_life.fishing.landing_escaped", "message.fishing_life.fishing.fail_landing_failed");
		}
	}

	private static void escapeFish(final ServerPlayer player, final Session session, final String msgKey) {
		escapeFish(player, session, msgKey, msgKey);
	}

	// reasonKey = alasan spesifik untuk kartu gagal di HUD client.
	private static void escapeFish(final ServerPlayer player, final Session session, final String msgKey,
			final String reasonKey) {
		endSession(player);
		player.sendOverlayMessage(Component.translatable(msgKey).withStyle(ChatFormatting.GRAY));
		ServerPlayNetworking.send(player, FishingCatchPayload.failure(reasonKey));
	}

	public static void sendFailCard(final ServerPlayer player, final String reasonKey) {
		if (player != null) {
			ServerPlayNetworking.send(player, FishingCatchPayload.failure(reasonKey));
		}
	}

	private static void succeed(ServerPlayer player, Session session) {
		splashAt(player, session.hook, 22, 0.45D);
		// Lepas sesi dulu supaya retrieve tidak terintercept mixin.
		endSessionRaw(player);
		sync(player, session, false);
		PendingCatch pending = snapshotCatch(player);
		ItemStack stack = player.getItemInHand(session.hand);
		FishingHookAccessor accessor = (FishingHookAccessor) session.hook;
		accessor.fishinglife$setNibble(Math.max(FROZEN_NIBBLE, 10));
		accessor.fishinglife$setBiting(true);
		int damage = session.hook.retrieve(stack);
		if (damage > 0 && !stack.isEmpty()) {
			stack.hurtAndBreak(damage, player, session.hand.asEquipmentSlot());
		}
		RandomSource spotRandom = player.level().getRandom();
		if (session.difficulty == Difficulty.LEGENDARY) {
			// Hadiah bos v0.4: ikan legendaris + trofi + 3 koin emas.
			// Bonus cuaca/bioma dilewati — ini tangkapan ekstra sesi bos.
			FishConfig.SpeciesDef legendaryDef = session.chosen != null && session.chosen.tier() == 6 ? session.chosen : FishConfig.pickTier(spotRandom, 6);
			player.drop(new ItemStack(ModItems.rawItem(legendaryDef.id())), false);
			player.drop(new ItemStack(ModItems.LEGENDARY_TROPHY), false);
			player.drop(new ItemStack(ModItems.COIN_GOLD, 3), false);
			pending.legendary = true;
		} else {
			// Tangkapan utama kustom: pool mengikuti level joran + tag lokasi spot.
			FishConfig.SpeciesDef mainCatch = session.chosen != null ? session.chosen : FishConfig.pick(spotRandom, session.rodLevel, FishingSpot.locationTags(session.spotType));
			player.drop(new ItemStack(ModItems.rawItem(mainCatch.id())), false);
			weatherBonus(player, session.hook);
			// Ikan khas bioma spot (v0.3): peluang mengikuti kualitas spot.
			if (spotRandom.nextFloat() < FishingSpot.biomeChance(session.spotQuality)) {
				FishConfig.SpeciesDef extraCatch = FishConfig.pick(spotRandom, session.rodLevel,
						FishingSpot.locationTags(session.spotType));
				player.drop(new ItemStack(ModItems.rawItem(extraCatch.id())), false);
			}
			// Harta karun laut dalam v0.4: 25% di DEEP_SEA.
			if (session.spotType == FishingSpot.Type.DEEP_SEA && spotRandom.nextFloat() < 0.25f) {
				ItemStack treasure = deepSeaTreasure(spotRandom);
				player.drop(treasure, false);
				player.sendOverlayMessage(Component.translatable(
						"message.fishing_life.fishing.deep_sea_treasure",
						treasure.getHoverName()).withStyle(ChatFormatting.AQUA));
			}
		}
		pending.chosenSpeciesId = session.chosen != null ? session.chosen.id() : null;
		pending.baseLengthCm = session.chosenLengthCm;
		pending.fightTicks = session.fightTicks;
		pending.legendary = session.difficulty == Difficulty.LEGENDARY;
		pending.rodLevel = session.rodLevel;
		pending.sizeMult = FishingSpot.sizeMult(session.spotQuality);
		pending.shinyBonus = FishingSpot.shinyBonus(session.spotQuality);
		PENDING_CATCHES.put(player.getUUID(), pending);
		player.sendOverlayMessage(Component.translatable(
				"message.fishing_life.fishing.success").withStyle(ChatFormatting.GREEN));
	}

	private static void snapLine(ServerPlayer player, Session session) {
		endSessionRaw(player);
		sync(player, session, false);
		session.hook.discard();
		player.fishing = null;
		ItemStack stack = player.getItemInHand(session.hand);
		if (!stack.isEmpty()) {
			stack.hurtAndBreak(24, player, session.hand.asEquipmentSlot());
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, 1.0f, 0.8f);
		player.sendSystemMessage(Component.translatable("message.fishing_life.fishing.line_snapped")
			.withStyle(ChatFormatting.RED));
		ServerPlayNetworking.send(player, FishingCatchPayload.failure("message.fishing_life.fishing.fail_line_broke"));
	}

	private static void endSession(ServerPlayer player) {
		Session removed = endSessionRaw(player);
		if (removed != null) {
			sync(player, removed, false);
			// Sesi batal/kedaluwarsa: lepas gigitan yang dibekukan supaya kail
			// bisa di-retrieve biasa / menunggu gigitan berikutnya.
			if (removed.hook != null && !removed.hook.isRemoved() && player.fishing == removed.hook) {
				unfreezeHook(removed.hook);
			}
		}
	}

	private static Session endSessionRaw(ServerPlayer player) {
		return SESSIONS.remove(player.getUUID());
	}

	private static void sync(ServerPlayer player, Session session, boolean active) {
		long tick = session.startTick;
		MinecraftServer server = player.level().getServer();
		if (server != null) {
			tick = server.getTickCount();
		}
		int stateInt = switch (session.phase) {
			case WAITING -> 0;
			case HOOKSET -> 1;
			case FIGHT -> 2;
			case LANDING -> 3;
		};
		float stamina01 = session.maxStamina > 0 ? (float) Math.max(0.0D, Math.min(1.0D, session.stamina / session.maxStamina)) : 0.0f;
		float timer01 = 0.0f;
		if (session.phase == Session.Phase.HOOKSET && session.hooksetWindowTicks > 0) {
			timer01 = (float) Math.max(0.0D, Math.min(1.0D, (double) (session.hooksetDeadlineTick - tick) / (double) session.hooksetWindowTicks));
		} else if (session.phase == Session.Phase.LANDING) {
			double landingTicks = Math.max(1.0D, FishingMechanicsConfig.settings().landingWindowSec() * 20.0D);
			timer01 = (float) Math.max(0.0D, Math.min(1.0D, (double) (session.landingDeadlineTick - tick) / landingTicks));
		} else if (session.phase == Session.Phase.FIGHT) {
			timer01 = stamina01;
		}
		float tensionPct = session.gear != null ? (float) Math.max(0.0D, Math.min(100.0D, session.tensionAbs / session.gear.maxLineTension() * 100.0D)) : session.tension;
		float progressCompat = switch (session.phase) {
			case WAITING -> session.progress;
			case HOOKSET -> 30.0f + timer01 * 20.0f;
			case FIGHT -> (1.0f - stamina01) * 100.0f;
			case LANDING -> 100.0f;
		};
		int fishStateInt = switch (session.fishState) {
			case CALM -> 0;
			case RUN -> 1;
			case JUMP -> 2;
		};
		int speciesIdx = session.chosen != null ? FishConfig.indexOf(session.chosen.id()) : -1;
		int fishTier = session.chosen != null ? session.chosen.tier() : 0;
		ServerPlayNetworking.send(player, new FishingSyncPayload(progressCompat, tensionPct,
				session.timingPos(tick), session.zoneMin(), session.zoneMax(), active,
				stateInt, stamina01, (float) session.distance01, (float) session.drag01, timer01, session.bobberState,
				fishStateInt, speciesIdx, fishTier, (float) session.chosenWeightKg, session.chosenLengthCm));
	}

	private static boolean holdsRod(ServerPlayer player, net.minecraft.world.item.Item rod) {
		return player.getItemInHand(InteractionHand.MAIN_HAND).is(rod)
			|| player.getItemInHand(InteractionHand.OFF_HAND).is(rod);
	}

	private static Difficulty rollDifficulty(ServerPlayer player, FishingHook hook, int baitTier,
			FishingSpot.Spot spot) {
		RandomSource random = player.level().getRandom();
		// Legendaris v0.4: roll terpisah duluan — GREAT 3% (laut dalam GREAT 5%),
		// GOOD 1%, POOR tidak pernah. Menang = sesi bos.
		// Legendaris hanya untuk joran level 40 (Golden Dragon Upgraded).
		int rodLevel = Math.max(CustomRodItem.rodLevelOf(player.getItemInHand(InteractionHand.MAIN_HAND)),
				CustomRodItem.rodLevelOf(player.getItemInHand(InteractionHand.OFF_HAND)));
		if (spot != null && rodLevel >= 40) {
			float legendaryChance = switch (spot.quality()) {
				case GREAT -> spot.type() == FishingSpot.Type.DEEP_SEA ? 0.05f : 0.03f;
				case GOOD -> 0.01f;
				default -> 0.0f;
			};
			if (random.nextFloat() < legendaryChance) {
				return Difficulty.LEGENDARY;
			}
		}
		float roll = random.nextFloat();
		// Rod kustom lebih mudah sesuai tier; joran biasa paling sulit.
		// Golden Dragon langka 2%/kuat 20%; Kings+Blue Dragon 4%/26%;
		// Regular 7%/28%; biasa 10%/30%. Varian upgraded satu tier lebih mudah.
		float rareChance = 0.10f;
		float strongChance = 0.30f;
		if (holdsRod(player, ModItems.GOLDEN_DRAGON_ROD_UPGRADED)) {
			rareChance = 0.01f;
			strongChance = 0.16f;
		} else if (holdsRod(player, ModItems.GOLDEN_DRAGON_ROD)) {
			rareChance = 0.02f;
			strongChance = 0.20f;
		} else if (holdsRod(player, ModItems.KINGS_BLUE_ROD_UPGRADED)
				|| holdsRod(player, ModItems.BLUE_DRAGON_ROD_UPGRADED)) {
			rareChance = 0.02f;
			strongChance = 0.22f;
		} else if (holdsRod(player, ModItems.KINGS_BLUE_ROD) || holdsRod(player, ModItems.BLUE_DRAGON_ROD)) {
			rareChance = 0.04f;
			strongChance = 0.26f;
		} else if (holdsRod(player, ModItems.REGULAR_ROD_UPGRADED)) {
			rareChance = 0.04f;
			strongChance = 0.24f;
		} else if (holdsRod(player, ModItems.REGULAR_ROD)) {
			rareChance = 0.07f;
			strongChance = 0.28f;
		}
		// Cuaca/waktu: hujan & malam sedikit menurunkan peluang RARE/STRONG
		// (ikan besar lebih aktif); kompensasi ditangani bonus tangkapan.
		boolean raining = hook != null && player.level().isRainingAt(hook.blockPosition());
		long timeOfDay = (player.level() instanceof ServerLevel sl
				? sl.getOverworldClockTime() : player.level().getGameTime()) % 24000L;
		boolean night = timeOfDay >= 13000L && timeOfDay < 23000L;
		if (raining) {
			rareChance *= 0.8f;
			strongChance *= 0.95f;
		}
		if (night) {
			rareChance *= 0.85f;
			strongChance *= 0.95f;
		}
		// Umpan: tier 1/2/3 menurunkan peluang sulit bertahap.
		float baitMult = switch (baitTier) {
			case 1 -> 0.9f;
			case 2 -> 0.8f;
			case 3 -> 0.65f;
			default -> 1.0f;
		};
		rareChance *= baitMult;
		strongChance *= baitMult;
		// Kualitas spot v0.3: GREAT lebih mudah (×0.85), POOR lebih sulit (×1.15).
		if (spot != null) {
			float spotMult = switch (spot.quality()) {
				case GREAT -> 0.85f;
				case POOR -> 1.15f;
				default -> 1.0f;
			};
			rareChance *= spotMult;
			strongChance *= spotMult;
		}
		if (roll < rareChance) {
			return Difficulty.RARE;
		}
		if (roll < rareChance + strongChance) {
			return Difficulty.STRONG;
		}
		return Difficulty.COMMON;
	}

	private static InteractionHand rodHand(ServerPlayer player) {
		if (isFishingRod(player.getItemInHand(InteractionHand.MAIN_HAND))) {
			return InteractionHand.MAIN_HAND;
		}
		if (isFishingRod(player.getItemInHand(InteractionHand.OFF_HAND))) {
			return InteractionHand.OFF_HAND;
		}
		return null;
	}

	private static boolean rodInHand(ServerPlayer player, InteractionHand hand) {
		return isFishingRod(player.getItemInHand(hand));
	}

	private static boolean isFishingRod(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof FishingRodItem;
	}

	// Ringkasan debug sesi untuk perintah /fishinglife debug (Step 7):
	// fase, tension/stamina/distance/drag, sisa window hook-set/landing,
	// status ikan, dan identitas ikan terpilih (bila sudah di-roll).
	public static String debugInfo(final ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		if (session == null) {
			return "FishingLife debug: tidak ada sesi aktif untuk " + player.getGameProfile().name()
					+ " (lempar joran ke air, jangan sneak).";
		}
		long tick = player.level().getServer() != null ? player.level().getServer().getTickCount() : session.startTick;
		double tensionPct = session.gear != null && session.gear.maxLineTension() > 0.0D
				? session.tensionAbs / session.gear.maxLineTension() * 100.0D : 0.0D;
		double staminaPct = session.maxStamina > 0.0D ? session.stamina / session.maxStamina * 100.0D : 0.0D;
		String fish = session.chosen != null
				? session.chosen.id() + " tier" + session.chosen.tier()
						+ " " + String.format(java.util.Locale.ROOT, "%.2f", session.chosenWeightKg) + "kg"
						+ " " + session.chosenLengthCm + "cm"
				: "(belum di-roll)";
		long windowLeft = switch (session.phase) {
			case HOOKSET -> Math.max(0L, session.hooksetDeadlineTick - tick);
			case LANDING -> Math.max(0L, session.landingDeadlineTick - tick);
			default -> -1L;
		};
		return String.format(java.util.Locale.ROOT,
				"FishingLife debug: phase=%s bobber=%d tension=%.0f%% stamina=%.0f%% distance=%.2f drag=%.2f "
						+ "fishState=%s activity=%.2f windowLeftTicks=%d fish=%s",
				session.phase, session.bobberState, tensionPct, staminaPct, session.distance01, session.drag01,
				session.fishState, session.activity, windowLeft, fish);
	}
}
