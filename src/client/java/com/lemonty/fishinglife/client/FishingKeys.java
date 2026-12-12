package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.FishingLife;
import com.lemonty.fishinglife.fishing.FishingCastPayload;
import com.lemonty.fishinglife.fishing.FishingMechanicsConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;

// Keybind opsional memancing (semua bisa diubah/di-unbind di Controls):
// - charged cast: TAHAN untuk mengisi kekuatan, LEPAS untuk melempar jauh.
//   Default R. Klik kanan vanilla tetap melempar/di-retrieve seperti biasa —
//   keybind ini tidak menggantikan keyUse sama sekali.
// - reel alternatif: TAHAN sebagai tambahan klik kanan saat minigame.
//   Default C (bisa diubah/di-unbind di Controls).
// - toggle animasi: sekali tekan untuk menyalakan/mematikan animasi prosedural.
//   Default EQUAL (bisa diubah/di-unbind di Controls).
// - landing: X, ATAU tap use (klik kanan) saat prompt landing muncul —
//   supaya bisa dimainkan di launcher sentuh tanpa keyboard.
// - drag (sentuh): tap attack (klik kiri) saat fight menyiklus preset drag.
public final class FishingKeys {
	public static KeyMapping chargedCast;
	public static KeyMapping reelAlt;
	public static KeyMapping toggleAnim;
	public static KeyMapping landingKey;
	private static boolean wasFullCharge;
	private static boolean chargeDirUp = true;
	private static float accuracyPhase = 0.0f;
	private static boolean prevUseDown = false;
	private static boolean prevAttackDown = false;

	private FishingKeys() {
	}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(FishingLife.id("fishing"));
		chargedCast = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.fishing_life.charged_cast", InputConstants.KEY_R, category));
		reelAlt = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.fishing_life.reel_alt", InputConstants.KEY_C, category));
		toggleAnim = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.fishing_life.toggle_animation", InputConstants.KEY_EQUALS, category));
		landingKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.fishing_life.landing", InputConstants.KEY_X, category));
	}

	public static boolean reelAltDown() {
		return reelAlt != null && reelAlt.isDown();
	}

	public static void tick(final Minecraft client) {
		if (client == null || client.player == null) {
			ClientFishing.clearCharging();
			wasFullCharge = false;
			return;
		}
		if (toggleAnim != null && toggleAnim.consumeClick()) {
			boolean enabled = ClientFishing.toggleAnimations();
			client.player.sendOverlayMessage(Component.translatable(
					enabled ? "message.fishing_life.anim_on" : "message.fishing_life.anim_off"));
		}
		if (landingKey != null && landingKey.consumeClick()) {
			ClientFishing.queueLandingPress();
		}
		// Klik kanan (use) sekali tekan saat charging = batal lemparan.
		boolean useDown = client.options != null && client.options.keyUse.isDown();
		boolean usePressed = useDown && !prevUseDown;
		prevUseDown = useDown;
		// Landing via tap use (sentuh/keyboard): rising edge use saat fase
		// LANDING (state 3) = tekan landing, sama seperti keybind X.
		if (usePressed && ClientFishing.active() && ClientFishing.state() == 3) {
			ClientFishing.queueLandingPress();
		}
		// Drag via tap attack (sentuh): rising edge attack saat FIGHT
		// (state 2) menyiklus preset drag — alternatif mouse wheel.
		boolean attackDown = client.options != null && client.options.keyAttack.isDown();
		boolean attackPressed = attackDown && !prevAttackDown;
		prevAttackDown = attackDown;
		if (attackPressed && ClientFishing.active() && ClientFishing.state() == 2) {
			ClientFishing.cycleDrag();
		}
		if (ClientFishing.charging() && usePressed) {
			ClientFishing.clearCharging();
			wasFullCharge = false;
			chargeDirUp = true;
			accuracyPhase = 0.0f;
			return;
		}
		// Layar terbuka (inventory dsb.): batalkan charge tanpa melempar.
		if (client.gui.screen() != null) {
			ClientFishing.clearCharging();
			wasFullCharge = false;
			return;
		}
		boolean holdingRod = false;
		for (InteractionHand hand : new InteractionHand[]{InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND}) {
			ItemStack stack = client.player.getItemInHand(hand);
			if (stack.getItem() instanceof FishingRodItem) {
				holdingRod = true;
				break;
			}
		}
		boolean canCharge = chargedCast != null && chargedCast.isDown()
				&& holdingRod && client.player.fishing == null
				&& client.player.isAlive() && !client.player.isSpectator();
		FishingMechanicsConfig.Settings cfg = FishingMechanicsConfig.settings();
		if (canCharge) {
			float step = 1.0f / Math.max(1.0f, (float) cfg.castMeterSpeedTicks());
			float power = ClientFishing.chargePower() + (chargeDirUp ? step : -step);
			if (power >= 1.0f) {
				power = 1.0f;
				chargeDirUp = false;
				if (!wasFullCharge) {
					wasFullCharge = true;
					client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, 1.4f);
				}
			} else if (power <= 0.0f) {
				power = 0.0f;
				chargeDirUp = true;
				wasFullCharge = false;
			}
			ClientFishing.setCharging(power);
			float sweep = Math.max(1.0f, (float) cfg.accuracySweepTicks());
			accuracyPhase = (accuracyPhase + 1.0f / sweep) % 2.0f;
			float cursor = accuracyPhase < 1.0f ? accuracyPhase : 2.0f - accuracyPhase;
			ClientFishing.setAccuracyCursor(cursor);
		} else if (ClientFishing.charging()) {
			float power = ClientFishing.clearCharging();
			wasFullCharge = false;
			chargeDirUp = true;
			accuracyPhase = 0.0f;
			if (holdingRod && client.player.fishing == null
					&& ClientPlayNetworking.canSend(FishingCastPayload.TYPE)) {
				float minPower = (float) cfg.minPower();
				// Ayunkan lengan joran (client) supaya animasi lempar FP/TP dan
				// origin senar vanilla mengikuti gerakan lempar — jalur R
				// sebelumnya tidak pernah swing sehingga senar tampak terlepas.
				InteractionHand rodHand = InteractionHand.MAIN_HAND;
				for (InteractionHand hand : new InteractionHand[]{InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND}) {
					if (client.player.getItemInHand(hand).getItem() instanceof FishingRodItem) {
						rodHand = hand;
						break;
					}
				}
				client.player.swing(rodHand);
				ClientPlayNetworking.send(new FishingCastPayload(
						Math.max(minPower, power), ClientFishing.accuracyCursor()));
			}
		}
	}
}
