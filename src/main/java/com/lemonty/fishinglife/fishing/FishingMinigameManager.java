package com.lemonty.fishinglife.fishing;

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
		final FishingHook hook;
		final InteractionHand hand;
		final Difficulty difficulty;
		final long startTick;
		// Tier umpan yang dipakai untuk lemparan ini (0=tanpa,1=cacing,2=udang,3=emas).
		final int baitTier;
		// Spot v0.3: tipe bioma & kualitas di posisi kail saat gigitan mulai.
		final FishingSpot.Type spotType;
		final FishingSpot.Quality spotQuality;
		float progress;
		float tension;
		volatile boolean reeling;
		volatile long lastReelTick = Long.MIN_VALUE / 2;
		boolean wasSneaking;
		long idleTicks;

		Session(FishingHook hook, InteractionHand hand, Difficulty difficulty, float progress, float tension,
				long startTick, int baitTier, FishingSpot.Type spotType, FishingSpot.Quality spotQuality) {
			this.hook = hook;
			this.hand = hand;
			this.difficulty = difficulty;
			this.progress = progress;
			this.tension = tension;
			this.startTick = startTick;
			this.baitTier = baitTier;
			this.spotType = spotType;
			this.spotQuality = spotQuality;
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

		PendingCatch(final long dueTick) {
			this.dueTick = dueTick;
		}
	}

	private static final Map<UUID, PendingCatch> PENDING_CATCHES = new HashMap<>();

	// Ukuran tangkapan acak per indeks ikan (cm): sarden kecil ... tuna besar.
	private static final int[][] SIZE_RANGE = {
		{8, 18}, {15, 35}, {20, 50}, {18, 40}, {40, 90}, {30, 70},
		{12, 30}, {6, 14}, {10, 25}, {15, 35}
	};

	private FishingMinigameManager() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(FishingSyncPayload.TYPE, FishingSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FishingJournalPayload.TYPE, FishingJournalPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FishingReelPayload.TYPE, FishingReelPayload.CODEC);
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
						&& ((FishingHookAccessor) hook).fishinglife$isBiting()) {
					InteractionHand hand = rodHand(player);
					if (hand != null) {
						Integer pendingBait = PENDING_BAIT.remove(player.getUUID());
						int baitTier = pendingBait == null ? 0 : pendingBait;
						// Spot v0.4: dari perahu di laut = laut dalam (DEEP_SEA).
						boolean inBoat = player.getVehicle() instanceof AbstractBoat;
						FishingSpot.Spot spot = player.level() instanceof ServerLevel serverLevel
								? FishingSpot.detect(serverLevel, hook.blockPosition(), inBoat)
								: new FishingSpot.Spot(FishingSpot.Type.LAKE, FishingSpot.Quality.POOR, 0);
						session = new Session(hook, hand, rollDifficulty(player, hook, baitTier, spot),
							30.0F,
							10.0F, tick, baitTier, spot.type(), spot.quality());
						session.wasSneaking = player.isShiftKeyDown();
						SESSIONS.put(player.getUUID(), session);
						freezeHook(hook);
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
			if (sneakingNow && !session.wasSneaking) {
				endSession(player);
				player.sendOverlayMessage(Component.translatable(
						"message.fishing_life.fishing.cancelled").withStyle(ChatFormatting.GRAY));
				continue;
			}
			session.wasSneaking = sneakingNow;
			boolean reeling = session.reeling && tick - session.lastReelTick <= REEL_FRESH_TICKS;
			// Anti soft-lock: sesi kedaluwarsa / dibiarkan idle terlalu lama
			// diakhiri dan gigitan dilepas agar kail kembali normal.
			if (tick - session.startTick > SESSION_TIMEOUT_TICKS) {
				endSession(player);
				continue;
			}
			if (reeling) {
				session.idleTicks = 0L;
			} else if (++session.idleTicks > IDLE_TIMEOUT_TICKS) {
				endSession(player);
				continue;
			}
			float progressMult = (float) 1.0D;
			float tensionMult = (float) 1.0D;
			if (reeling) {
				// Timing bar: reeling di zona sempurna = progress ×1.6 & tension
				// ×0.45; di luar zona tension ×1.2 (ikan meronta).
				boolean perfect = session.inZone(tick);
				if (perfect) {
					progressMult = 1.6f;
					tensionMult = 0.45f;
				} else {
					tensionMult = 1.2f;
				}
				session.progress += session.difficulty.progressReel * progressMult;
				session.tension += session.difficulty.tensionReel * tensionMult;
			} else {
				session.progress -= session.difficulty.progressIdle * progressMult;
				session.tension -= session.difficulty.tensionIdle * tensionMult;
			}
			session.progress = clamp100(session.progress);
			session.tension = clamp100(session.tension);
			if (session.tension >= 100.0f) {
				snapLine(player, session);
				continue;
			}
			if (session.progress >= 100.0f) {
				succeed(player, session);
				continue;
			}
			freezeHook(session.hook);
			if (showHud) {
				sync(player, session, true);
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
			// Legendaris v0.4: ukuran bos 120–200 cm (×pengali spot), dicatat
			// terpisah + poin turnamen besar.
			if (entry.getValue().legendary) {
				RandomSource bossRandom = serverLevel.getRandom();
				int bossSize = 120 + bossRandom.nextInt(81);
				bossSize = Math.max(1, Math.round(bossSize * entry.getValue().sizeMult));
				state.recordLegendary(player.getUUID(), bossSize);
				FishingTournamentManager.addLegendaryPoints(player);
				player.sendOverlayMessage(Component.translatable(
						"message.fishing_life.fishing.legendary_caught",
						bossSize).withStyle(ChatFormatting.GOLD));
			}
			for (Map.Entry<net.minecraft.world.item.Item, Integer> gain : gained.entrySet()) {
				int amount = -gain.getValue();
				int fishIdx = ModItems.FISH_RAW.indexOf(gain.getKey());
				if (amount > 0 && fishIdx >= 0) {
					RandomSource random = serverLevel.getRandom();
					for (int i = 0; i < amount; i++) {
						int sizeCm = SIZE_RANGE[fishIdx][0]
								+ random.nextInt(SIZE_RANGE[fishIdx][1] - SIZE_RANGE[fishIdx][0] + 1);
						sizeCm = Math.max(1, Math.round(sizeCm * entry.getValue().sizeMult));
						// Shiny v0.3: basis 1.5% + bonus spot; ukuran ×1.5–2.0.
						boolean shiny = random.nextFloat() < 0.015f + entry.getValue().shinyBonus;
						if (shiny) {
							sizeCm = Math.round(sizeCm * (1.5f + random.nextFloat() * 0.5f));
						}
						state.recordCatch(player.getUUID(), fishIdx, sizeCm, 1, shiny);
						// Turnamen v0.4: poin per ikan (ukuran + bonus shiny).
						FishingTournamentManager.addPoints(player, sizeCm, shiny);
						if (shiny) {
							player.sendOverlayMessage(Component.translatable(
									"message.fishing_life.fishing.shiny",
									gain.getKey().getDefaultInstance().getHoverName())
								.withStyle(ChatFormatting.GOLD));
						}
					}
				}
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
				int idx = random.nextBoolean() ? 0 : 1;
				player.drop(new ItemStack(ModItems.FISH_RAW.get(idx)), false);
			}
			if (random.nextFloat() < (player.level().isThundering() ? 0.20f : 0.08f)) {
				player.drop(new ItemStack(ModItems.COIN_COPPER), false);
			}
		}
		if (night) {
			if (random.nextFloat() < 0.20f) {
				int idx = random.nextBoolean() ? 2 : 5;
				player.drop(new ItemStack(ModItems.FISH_RAW.get(idx)), false);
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
			player.drop(new ItemStack(ModItems.LEGENDARY_FISH), false);
			player.drop(new ItemStack(ModItems.LEGENDARY_TROPHY), false);
			player.drop(new ItemStack(ModItems.COIN_GOLD, 3), false);
			pending.legendary = true;
		} else {
			weatherBonus(player, session.hook);
			// Ikan khas bioma spot (v0.3): peluang mengikuti kualitas spot.
			if (spotRandom.nextFloat() < FishingSpot.biomeChance(session.spotQuality)) {
				int idx = FishingSpot.biomeFishIdx(session.spotType, spotRandom);
				player.drop(new ItemStack(ModItems.FISH_RAW.get(idx)), false);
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
		ServerPlayNetworking.send(player, new FishingSyncPayload(session.progress, session.tension,
				session.timingPos(tick), session.zoneMin(), session.zoneMax(), active));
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
		if (spot != null) {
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
}
