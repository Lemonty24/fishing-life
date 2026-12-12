package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.mixin.FishingHookAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.projectile.FishingHook;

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
	// --- State animasi joran orang-pertama (orisinal, prosedural per tick) ---
	private static volatile int animTime;
	private static volatile int castTicks = -1;
	private static volatile int biteTicks = -1;
	private static volatile int catchTicks = -1;
	private static boolean prevHookPresent;
	private static boolean prevBiting;

	private ClientFishing() {
	}

	public static void set(final float newProgress, final float newTension, final boolean newActive) {
		set(newProgress, newTension, 0.0f, 40.0f, 60.0f, newActive);
	}

	public static void set(final float newProgress, final float newTension, final float newTiming,
			final float newZoneMin, final float newZoneMax, final boolean newActive) {
		// Sesi berakhir dengan progress tinggi = tangkapan berhasil -> picu animasi catch.
		if (active && !newActive && progress >= 80.0f) {
			catchTicks = 0;
		}
		progress = Math.max(0.0f, Math.min(100.0f, newProgress));
		tension = Math.max(0.0f, Math.min(100.0f, newTension));
		timing = Math.max(0.0f, Math.min(100.0f, newTiming));
		timingZoneMin = Math.max(0.0f, Math.min(100.0f, newZoneMin));
		timingZoneMax = Math.max(0.0f, Math.min(100.0f, newZoneMax));
		active = newActive;
	}

	public static void reset() {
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
		prevHookPresent = false;
		prevBiting = false;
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
			if (catchTicks > 20) {
				catchTicks = -1;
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
		}
		prevHookPresent = hookPresent;
		prevBiting = biting;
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
