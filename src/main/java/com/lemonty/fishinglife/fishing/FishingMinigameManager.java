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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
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
		COMMON(0.85f, 0.55f, 0.15f, 1.10f),
		STRONG(0.70f, 0.80f, 0.20f, 1.30f),
		RARE(0.65f, 1.05f, 0.25f, 1.60f);

		// [progressReel, tensionReel, progressIdle, tensionIdle]
		final float progressReel;
		final float tensionReel;
		final float progressIdle;
		final float tensionIdle;

		Difficulty(float progressReel, float tensionReel, float progressIdle, float tensionIdle) {
			this.progressReel = progressReel;
			this.tensionReel = tensionReel;
			this.progressIdle = progressIdle;
			this.tensionIdle = tensionIdle;
		}
	}

	private static final class Session {
		final FishingHook hook;
		final InteractionHand hand;
		final Difficulty difficulty;
		final long startTick;
		float progress;
		float tension;
		volatile boolean reeling;
		volatile long lastReelTick = Long.MIN_VALUE / 2;
		boolean wasSneaking;
		long idleTicks;

		Session(FishingHook hook, InteractionHand hand, Difficulty difficulty, float progress, float tension,
				long startTick) {
			this.hook = hook;
			this.hand = hand;
			this.difficulty = difficulty;
			this.progress = progress;
			this.tension = tension;
			this.startTick = startTick;
		}
	}

	private FishingMinigameManager() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(FishingSyncPayload.TYPE, FishingSyncPayload.CODEC);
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
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
			SESSIONS.remove(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SESSIONS.clear());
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
			sync(serverPlayer, removed.progress, removed.tension, false);
			if (removed.hook != null && !removed.hook.isRemoved() && player.fishing == removed.hook) {
				unfreezeHook(removed.hook);
			}
		}
	}

	private static void onServerTick(MinecraftServer server) {
		long tick = server.getTickCount();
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
						session = new Session(hook, hand, rollDifficulty(player),
							30.0F,
							10.0F, tick);
						session.wasSneaking = player.isShiftKeyDown();
						SESSIONS.put(player.getUUID(), session);
						freezeHook(hook);
						splashAt(player, hook, 10, 0.25D);
						sync(player, session.progress, session.tension, true);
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
				sync(player, session.progress, session.tension, true);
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

	private static void succeed(ServerPlayer player, Session session) {
		splashAt(player, session.hook, 22, 0.45D);
		// Lepas sesi dulu supaya retrieve tidak terintercept mixin.
		endSessionRaw(player);
		sync(player, session.progress, session.tension, false);
		ItemStack stack = player.getItemInHand(session.hand);
		FishingHookAccessor accessor = (FishingHookAccessor) session.hook;
		accessor.fishinglife$setNibble(Math.max(FROZEN_NIBBLE, 10));
		accessor.fishinglife$setBiting(true);
		int damage = session.hook.retrieve(stack);
		if (damage > 0 && !stack.isEmpty()) {
			stack.hurtAndBreak(damage, player, session.hand.asEquipmentSlot());
		}
		player.sendOverlayMessage(Component.translatable(
				"message.fishing_life.fishing.success").withStyle(ChatFormatting.GREEN));
	}

	private static void snapLine(ServerPlayer player, Session session) {
		endSessionRaw(player);
		sync(player, session.progress, session.tension, false);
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
			sync(player, removed.progress, removed.tension, false);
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

	private static void sync(ServerPlayer player, float progress, float tension, boolean active) {
		ServerPlayNetworking.send(player, new FishingSyncPayload(progress, tension, active));
	}

	private static boolean holdsRod(ServerPlayer player, net.minecraft.world.item.Item rod) {
		return player.getItemInHand(InteractionHand.MAIN_HAND).is(rod)
			|| player.getItemInHand(InteractionHand.OFF_HAND).is(rod);
	}

	private static Difficulty rollDifficulty(ServerPlayer player) {
		RandomSource random = player.level().getRandom();
		float roll = random.nextFloat();
		// Rod kustom lebih mudah sesuai tier; joran biasa paling sulit.
		// Golden Dragon langka 2%/kuat 20%; Kings+Blue Dragon 4%/26%;
		// Regular 7%/28%; biasa 10%/30%.
		float rareChance = 0.10f;
		float strongChance = 0.30f;
		if (holdsRod(player, ModItems.GOLDEN_DRAGON_ROD)) {
			rareChance = 0.02f;
			strongChance = 0.20f;
		} else if (holdsRod(player, ModItems.KINGS_BLUE_ROD) || holdsRod(player, ModItems.BLUE_DRAGON_ROD)) {
			rareChance = 0.04f;
			strongChance = 0.26f;
		} else if (holdsRod(player, ModItems.REGULAR_ROD)) {
			rareChance = 0.07f;
			strongChance = 0.28f;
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
