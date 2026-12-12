package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.fishing.FishingCatchPayload;
import com.lemonty.fishinglife.mixin.FishingHookAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Status minigame memancing pemain lokal di sisi client, diperbarui dari
// `FishingSyncPayload` (ditulis di client thread lewat execute di receiver).
// cameraBlend (0–1) animasi geser kamera, digerakkan tiap client tick.
public final class ClientFishing {
	private static volatile boolean active;
	private static volatile float progress;
	private static volatile float tension;
	private static volatile float timing;
	private static volatile float timingZoneMin;
	private static volatile float timingZoneMax;
	private static volatile float cameraBlend;
	private static volatile int fishingState;
	private static volatile float stamina01;
	private static volatile float distance01 = 1.0f;
	private static volatile float drag01 = 0.5f;
	private static volatile float timer01;
	private static volatile int bobberState;
	private static volatile float accuracyCursor = 0.5f;
	private static volatile boolean landingQueued;
	// --- Data ikan dari sync baru (FishingSyncPayload field tambahan) ---
	private static volatile int fishState; // 0 calm, 1 run, 2 jump
	private static volatile int speciesIdx = -1;
	private static volatile int fishTier;
	private static volatile float fishWeightKg;
	private static volatile int fishLengthCm;
	// --- Kartu hasil tangkap/gagal terakhir (FishingCatchPayload) ---
	private static volatile FishingCatchPayload catchCard;
	private static volatile long catchCardExpiryMs;
	// --- State animasi joran orang-pertama (orisinal, prosedural per tick) ---
	private static volatile int animTime;
	private static volatile int castTicks = -1;
	private static volatile int biteTicks = -1;
	private static volatile int catchTicks = -1;
	private static volatile int failTicks = -1;
	private static boolean prevHookPresent;
	private static boolean prevBiting;
	// --- Charged-cast & reel opsional (keybind, lihat FishingKeys) ---
	private static volatile boolean charging;
	private static volatile float chargePower;
	private static volatile boolean reelingNow;
	private static volatile boolean animationsEnabled = true;
	// Tick animasi saat kail pemain lain pertama terlihat (untuk fase cast
	// pemain remote di third-person; sinkronisasi sesi hanya untuk lokal).
	private static final Map<UUID, Integer> remoteCastStart = new HashMap<>();

	private ClientFishing() {
	}

	public static void set(final float newProgress, final float newTension, final boolean newActive) {
		set(newProgress, newTension, 0.0f, 40.0f, 60.0f, newActive);
	}

	public static void set(final float newProgress, final float newTension, final float newTiming,
			final float newZoneMin, final float newZoneMax, final boolean newActive) {
		// Sesi berakhir dengan progress tinggi = tangkapan berhasil -> picu animasi catch.
		// Sesi berakhir dengan tension nyaris penuh = senar putus -> animasi fail.
		if (active && !newActive && progress >= 80.0f) {
			catchTicks = 0;
		} else if (active && !newActive && tension >= 90.0f) {
			failTicks = 0;
		}
		progress = Math.max(0.0f, Math.min(100.0f, newProgress));
		tension = Math.max(0.0f, Math.min(100.0f, newTension));
		timing = Math.max(0.0f, Math.min(100.0f, newTiming));
		timingZoneMin = Math.max(0.0f, Math.min(100.0f, newZoneMin));
		timingZoneMax = Math.max(0.0f, Math.min(100.0f, newZoneMax));
		active = newActive;
	}

	public static void reset() {
		fishingState = 0;
		stamina01 = 0.0f;
		distance01 = 1.0f;
		drag01 = 0.5f;
		timer01 = 0.0f;
		bobberState = 0;
		accuracyCursor = 0.5f;
		landingQueued = false;
		fishState = 0;
		speciesIdx = -1;
		fishTier = 0;
		fishWeightKg = 0.0f;
		fishLengthCm = 0;
		catchCard = null;
		catchCardExpiryMs = 0L;
		active = false;
		progress = 0.0f;
		tension = 0.0f;
		timing = 0.0f;
		timingZoneMin = 40.0f;
		timingZoneMax = 60.0f;
		cameraBlend = 0.0f;
		animTime = 0;
		castTicks = -1;
		biteTicks = -1;
		catchTicks = -1;
		failTicks = -1;
		prevHookPresent = false;
		prevBiting = false;
		charging = false;
		chargePower = 0.0f;
		reelingNow = false;
		synchronized (remoteCastStart) {
			remoteCastStart.clear();
		}
	}


	public static void setSession(final float newProgress, final float newTension, final float newTiming,
			final float newZoneMin, final float newZoneMax, final boolean newActive,
			final int newState, final float newStamina01, final float newDistance01,
			final float newDrag01, final float newTimer01, final int newBobberState) {
		setSession(newProgress, newTension, newTiming, newZoneMin, newZoneMax, newActive,
				newState, newStamina01, newDistance01, newDrag01, newTimer01, newBobberState,
				0, -1, 0, 0.0f, 0);
	}

	public static void setSession(final float newProgress, final float newTension, final float newTiming,
			final float newZoneMin, final float newZoneMax, final boolean newActive,
			final int newState, final float newStamina01, final float newDistance01,
			final float newDrag01, final float newTimer01, final int newBobberState,
			final int newFishState, final int newSpeciesIdx, final int newFishTier,
			final float newFishWeightKg, final int newFishLengthCm) {
		set(newProgress, newTension, newTiming, newZoneMin, newZoneMax, newActive);
		fishingState = newState;
		stamina01 = Math.max(0.0f, Math.min(1.0f, newStamina01));
		distance01 = Math.max(0.0f, Math.min(1.0f, newDistance01));
		timer01 = Math.max(0.0f, Math.min(1.0f, newTimer01));
		bobberState = newBobberState;
		fishState = newFishState;
		speciesIdx = newSpeciesIdx;
		fishTier = newFishTier;
		fishWeightKg = newFishWeightKg;
		fishLengthCm = newFishLengthCm;
		if (newActive) {
			drag01 = Math.max(0.0f, Math.min(1.0f, newDrag01));
		}
	}

	public static int fishState() {
		return fishState;
	}

	public static int speciesIdx() {
		return speciesIdx;
	}

	public static int fishTier() {
		return fishTier;
	}

	public static float fishWeightKg() {
		return fishWeightKg;
	}

	public static int fishLengthCm() {
		return fishLengthCm;
	}

	// Siklus preset drag untuk kontrol sentuh (tap attack saat fight):
	// 0.25 → 0.5 → 0.75 → 1.0 → 0.25 …
	public static void cycleDrag() {
		float[] presets = {0.25f, 0.5f, 0.75f, 1.0f};
		float next = presets[0];
		for (float preset : presets) {
			if (drag01 < preset - 0.01f) {
				next = preset;
				break;
			}
			next = preset;
		}
		// Lewati preset yang sama persis dengan nilai sekarang.
		if (Math.abs(next - drag01) < 0.01f) {
			next = presets[0];
		}
		drag01 = next;
	}

	// Tampilkan kartu hasil tangkap/gagal selama ~7 detik (sukses) /
	// ~4.5 detik (gagal), digambar FishingMinigameBarElement.
	public static void setCatchCard(final FishingCatchPayload payload) {
		catchCard = payload;
		long shownMs = payload != null && payload.success() ? 7000L : 4500L;
		catchCardExpiryMs = System.currentTimeMillis() + shownMs;
	}

	public static FishingCatchPayload catchCard() {
		if (catchCard == null || System.currentTimeMillis() > catchCardExpiryMs) {
			return null;
		}
		return catchCard;
	}

	public static int state() {
		return fishingState;
	}

	public static float stamina01() {
		return stamina01;
	}

	public static float distance01() {
		return distance01;
	}

	public static float timer01() {
		return timer01;
	}

	public static int bobberState() {
		return bobberState;
	}

	public static float drag() {
		return drag01;
	}

	public static void adjustDrag(final float delta) {
		drag01 = Math.max(0.0f, Math.min(1.0f, drag01 + delta));
	}

	public static float accuracyCursor() {
		return accuracyCursor;
	}

	public static void setAccuracyCursor(final float value) {
		accuracyCursor = Math.max(0.0f, Math.min(1.0f, value));
	}

	public static void queueLandingPress() {
		landingQueued = true;
	}

	public static boolean consumeLandingPress() {
		boolean queued = landingQueued;
		landingQueued = false;
		return queued;
	}

	public static boolean animationsEnabled() {
		return animationsEnabled;
	}

	public static boolean toggleAnimations() {
		animationsEnabled = !animationsEnabled;
		return animationsEnabled;
	}

	public static boolean charging() {
		return charging;
	}

	public static float chargePower() {
		return chargePower;
	}

	public static void setCharging(final float power) {
		charging = true;
		chargePower = Math.max(0.0f, Math.min(1.0f, power));
	}

	public static float clearCharging() {
		float power = chargePower;
		charging = false;
		chargePower = 0.0f;
		return power;
	}

	public static boolean reelingNow() {
		return reelingNow;
	}

	public static void setReelingNow(final boolean value) {
		reelingNow = value;
	}

	public static int failTicks() {
		return failTicks;
	}

	// Umur kail pemain remote sejak pertama terlihat (-1 bila tak terlacak).
	public static int remoteCastAge(final UUID uuid) {
		synchronized (remoteCastStart) {
			Integer start = remoteCastStart.get(uuid);
			return start == null ? -1 : Math.max(0, animTime - start);
		}
	}

	public static int animTime() {
		return animTime;
	}

	public static int castTicks() {
		return castTicks;
	}

	public static int biteTicks() {
		return biteTicks;
	}

	public static int catchTicks() {
		return catchTicks;
	}

	// Lacak transisi hook/biting tiap client tick untuk picu fase animasi:
	// hook muncul = cast, biting mulai = tug, sesi selesai sukses = catch.
	public static void tickFishingAnimation() {
		animTime++;
		if (castTicks >= 0) {
			castTicks++;
		}
		if (biteTicks >= 0) {
			biteTicks++;
		}
		if (catchTicks >= 0) {
			catchTicks++;
			if (catchTicks > 40) {
				catchTicks = -1;
			}
		}
		if (failTicks >= 0) {
			failTicks++;
			if (failTicks > 24) {
				failTicks = -1;
			}
		}
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft != null ? minecraft.player : null;
		final FishingHook hook = player != null ? player.fishing : null;
		final boolean hookPresent = hook != null;
		if (hookPresent && !prevHookPresent) {
			castTicks = 0;
		}
		if (!hookPresent) {
			biteTicks = -1;
		}
		final boolean biting = hookPresent && ((FishingHookAccessor) (Object) hook).fishinglife$isBiting();
		if (biting && !prevBiting) {
			biteTicks = 0;
			if (animationsEnabled && hook != null && player != null) {
				// Cipratan kecil di titik gigitan (umpan disambar), lokal saja.
				splash(minecraft, hook.getX(), hook.getY() + 0.05, hook.getZ(), 7, false);
				player.playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.55f, 1.35f);
			}
		}
		if (catchTicks == 0 && animationsEnabled && player != null) {
			double lookX = player.getLookAngle().x;
			double lookZ = player.getLookAngle().z;
			splash(minecraft, player.getX() + lookX * 1.8, player.getY() + 0.35,
					player.getZ() + lookZ * 1.8, 16, true);
		}
		prevHookPresent = hookPresent;
		prevBiting = biting;
		// Lacak kail pemain lain untuk animasi third-person mereka di layar kita.
		if (minecraft != null && minecraft.level != null) {
			synchronized (remoteCastStart) {
				for (Entity entity : minecraft.level.entitiesForRendering()) {
					if (entity instanceof Player other && other != player) {
						if (other.fishing != null) {
							remoteCastStart.putIfAbsent(other.getUUID(), animTime);
						} else {
							remoteCastStart.remove(other.getUUID());
						}
					}
				}
			}
		}
	}

	private static void splash(final Minecraft minecraft, final double x, final double y,
			final double z, final int count, final boolean upward) {
		if (minecraft.level == null) {
			return;
		}
		java.util.Random random = new java.util.Random(animTime * 31L + count);
		for (int i = 0; i < count; i++) {
			minecraft.level.addParticle(ParticleTypes.SPLASH,
					x + (random.nextDouble() - 0.5) * 0.35,
					y + random.nextDouble() * 0.08,
					z + (random.nextDouble() - 0.5) * 0.35,
					(random.nextDouble() - 0.5) * 0.35,
					upward ? 0.22 + random.nextDouble() * 0.28 : 0.04 + random.nextDouble() * 0.1,
					(random.nextDouble() - 0.5) * 0.35);
		}
	}

	public static boolean bitingNow() {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft != null ? minecraft.player : null;
		return player != null && player.fishing != null
			&& ((FishingHookAccessor) (Object) player.fishing).fishinglife$isBiting();
	}

	public static boolean active() {
		return active;
	}

	public static float progress() {
		return progress;
	}

	public static float tension() {
		return tension;
	}

	public static float timing() {
		return timing;
	}

	public static float timingZoneMin() {
		return timingZoneMin;
	}

	public static float timingZoneMax() {
		return timingZoneMax;
	}

	public static boolean inTimingZone() {
		return timing >= timingZoneMin && timing <= timingZoneMax;
	}

	public static float cameraBlend() {
		return cameraBlend;
	}

	// Geser blend kamera mendekati target tiap tick (langkah 0.08 ≈ 12 tick penuh).
	public static void tickCameraBlend() {
		float target = shouldCameraShift() ? 1.0f : 0.0f;
		if (cameraBlend < target) {
			cameraBlend = Math.min(target, cameraBlend + 0.08f);
		} else if (cameraBlend > target) {
			cameraBlend = Math.max(target, cameraBlend - 0.08f);
		}
	}

	// Kamera hanya digeser saat orang pertama, bobber di air, dan bukan
	// creative/spectator/berkendara; config menu bisa mematikan kapan saja.
	public static boolean shouldCameraShift() {
		if (!true || !false) {
			return false;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.options == null) {
			return false;
		}
		LocalPlayer player = minecraft.player;
		if (player == null || player.fishing == null || !player.fishing.isInWater()) {
			return false;
		}
		if (!minecraft.options.getCameraType().isFirstPerson()) {
			return false;
		}
		return !player.getAbilities().instabuild && !player.isSpectator() && !player.isPassenger();
	}

	// Dipakai mixin kamera: jumlah geser saat ini (sudah termasuk blend).
	public static boolean cameraShiftActive() {
		return cameraBlend > 0.01f && shouldCameraShift();
	}
}
