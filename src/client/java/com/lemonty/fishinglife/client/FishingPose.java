package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.mixin.FishingHookAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;

// Animasi prosedural third-person orisinal (dihitung per frame di Java, bukan
// aset/keyframe dari mana pun): charge -> cast -> menunggu (sway) ->
// gigitan (tug) -> reel (pompa + getar saat tension tinggi) -> tangkapan
// (angkat joran) / senar putus (terkulai). Fase pemain lokal memakai status
// minigame; pemain lain memakai kail & status gigitan yang terlihat di client
// kita (tanpa data sesi mereka). Dipanggil dari mixin HumanoidModel di TAIL
// setupAnim, jadi pose vanilla (jalan, pegang item) tetap dasarnya.
public final class FishingPose {

	private FishingPose() {
	}

	public static void apply(final HumanoidModel<?> model, final HumanoidRenderState state) {
		if (!ClientFishing.animationsEnabled() || state == null || state.isUsingItem) {
			return;
		}
		if (!(state instanceof ArmedEntityRenderState armed)) {
			return;
		}
		boolean rightRod = armed.rightHandItemStack != null
				&& armed.rightHandItemStack.getItem() instanceof FishingRodItem;
		boolean leftRod = armed.leftHandItemStack != null
				&& armed.leftHandItemStack.getItem() instanceof FishingRodItem;
		if (!rightRod && !leftRod) {
			return;
		}
		// Hanya pemain (avatar); mob humanoid lain tidak dipose.
		if (!(state instanceof AvatarRenderState avatar)) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || minecraft.level == null) {
			return;
		}
		Player player = minecraft.level.getEntity(avatar.id) instanceof Player p ? p : null;
		if (player == null || player.isSpectator()) {
			return;
		}
		boolean rodIsRight = rightRod;
		ModelPart rodArm = rodIsRight ? model.rightArm : model.leftArm;
		ModelPart freeArm = rodIsRight ? model.leftArm : model.rightArm;
		float side = rodIsRight ? 1.0f : -1.0f;
		float seed = avatar.id * 0.37f;
		int t = ClientFishing.animTime();

		if (player == minecraft.player) {
			applyLocal(model, rodArm, freeArm, side, seed, t);
		} else {
			applyRemote(player, rodArm, freeArm, side, seed, t);
		}
	}

	private static void applyLocal(final HumanoidModel<?> model, final ModelPart rodArm,
			final ModelPart freeArm, final float side, final float seed, final int t) {
		if (ClientFishing.charging()) {
			float p = ClientFishing.chargePower();
			rodArm.xRot = 0.25f + 1.05f * p;
			rodArm.yRot = -0.35f * p * side;
			rodArm.zRot = 0.18f * p * side;
			freeArm.xRot = -0.25f * p;
			freeArm.zRot = -0.10f * p * side;
			model.body.yRot = 0.38f * p * side;
			model.body.xRot = 0.06f * p;
			model.head.yRot = -0.30f * p * side;
			model.head.xRot = -0.08f * p;
		} else if (ClientFishing.catchTicks() >= 0) {
			float ct = ClientFishing.catchTicks();
			float lift = easeOut(Math.min(ct / 8.0f, 1.0f));
			float lower = ct > 30.0f ? (ct - 30.0f) / 10.0f : 0.0f;
			float up = lift * (1.0f - lower);
			rodArm.xRot = lerp(-0.9f, -2.45f, up);
			rodArm.zRot = 0.15f * side * up;
			freeArm.xRot = lerp(-0.3f, -2.15f, up);
			freeArm.zRot = -0.2f * side * up;
			float bob = ct > 8.0f && ct < 30.0f ? (float) Math.sin(ct * 0.55) * 0.05f : 0.0f;
			model.body.xRot = lerp(0.10f, -0.08f, up) + bob;
			model.head.xRot = lerp(0.18f, -0.28f, up);
			model.body.yRot = 0.12f * side * (1.0f - up);
		} else if (ClientFishing.failTicks() >= 0) {
			float ft = ClientFishing.failTicks();
			float u = (float) Math.sin(Math.min(ft / 24.0f, 1.0f) * Math.PI);
			rodArm.xRot = lerp(-0.9f, 0.15f, u);
			rodArm.zRot = 0.1f * side * (1.0f - u);
			freeArm.xRot = lerp(-0.3f, 0.1f, u);
			model.body.xRot = lerp(0.10f, 0.32f, u);
			model.head.xRot = lerp(0.18f, 0.45f, u);
		} else if (ClientFishing.active()) {
			float tension = ClientFishing.tension();
			boolean reeling = ClientFishing.reelingNow();
			float pump = reeling ? (float) Math.sin(t * 0.38) : (float) Math.sin(t * 0.07 + seed) * 0.3f;
			float shake = tension > 70.0f
					? (float) Math.sin(t * 2.4) * (tension - 70.0f) / 100.0f * 0.14f : 0.0f;
			rodArm.xRot = -0.85f + pump * 0.28f + shake;
			rodArm.zRot = (0.15f + pump * 0.06f) * side;
			freeArm.xRot = reeling
					? -0.55f + (float) Math.sin(t * 0.38 - 1.2) * 0.35f
					: -0.32f + (float) Math.sin(t * 0.07 + 1.3 + seed) * 0.1f;
			freeArm.zRot = -0.08f * side;
			model.body.xRot = -0.04f - tension / 100.0f * 0.10f;
			model.body.yRot = 0.12f * side + pump * 0.05f * side;
			model.head.xRot = 0.24f;
			model.head.yRot = 0.15f * side;
		} else if (isLocalFishing()) {
			int castAge = Math.max(0, ClientFishing.castTicks());
			if (castAge < 14) {
				applyCastSwing(model, rodArm, freeArm, side, castAge / 14.0f);
			} else if (ClientFishing.bitingNow()) {
				int bt = Math.max(0, ClientFishing.biteTicks());
				applyBite(model, rodArm, freeArm, side, bt);
			} else {
				applyWait(model, rodArm, freeArm, side, seed, t);
			}
		} else {
			// Joran di tangan, kail belum dilempar: pegangan santai.
			rodArm.xRot = -0.22f + (float) Math.sin(t * 0.05 + seed) * 0.03f;
		}
	}

	private static void applyRemote(final Player player, final ModelPart rodArm,
			final ModelPart freeArm, final float side, final float seed, final int t) {
		if (player.fishing == null) {
			rodArm.xRot = -0.22f + (float) Math.sin(t * 0.05 + seed) * 0.03f;
			return;
		}
		// Pemain remote: hanya lengan yang dipose (body/head tetap vanilla),
		// fase berasal dari umur kail & status gigitan yang terlihat di client.
		int age = ClientFishing.remoteCastAge(player.getUUID());
		if (age >= 0 && age < 14) {
			float u = easeOut(age / 14.0f);
			rodArm.xRot = lerp(1.3f, -1.35f, u);
			freeArm.xRot = lerp(-0.2f, -0.55f, u);
		} else if (((FishingHookAccessor) (Object) player.fishing).fishinglife$isBiting()) {
			float pulse = Math.max(0.0f, (float) Math.sin(t * 0.85 + seed));
			rodArm.xRot = -0.95f - 0.4f * pulse;
			rodArm.zRot = (0.12f - 0.18f * pulse) * side;
			freeArm.xRot = -0.35f;
		} else {
			rodArm.xRot = -0.95f + (float) Math.sin(t * 0.06 + seed) * 0.05f;
			rodArm.zRot = 0.12f * side;
			freeArm.xRot = -0.35f + (float) Math.sin(t * 0.06 + 1.3 + seed) * 0.06f;
		}
	}

	private static void applyCastSwing(final HumanoidModel<?> model, final ModelPart rodArm,
			final ModelPart freeArm, final float side, final float rawU) {
		float u = easeOut(Math.min(1.0f, rawU));
		rodArm.xRot = lerp(1.3f, -1.35f, u);
		rodArm.yRot = lerp(-0.35f, 0.1f, u) * side;
		rodArm.zRot = lerp(0.18f, 0.12f, u) * side;
		freeArm.xRot = lerp(-0.2f, -0.55f, u);
		model.body.yRot = lerp(0.38f, -0.15f, u) * side;
		model.body.xRot = lerp(0.06f, 0.18f, u);
		model.head.xRot = lerp(-0.08f, 0.22f, u);
		model.head.yRot = lerp(-0.3f, 0.1f, u) * side;
	}

	private static void applyWait(final HumanoidModel<?> model, final ModelPart rodArm,
			final ModelPart freeArm, final float side, final float seed, final int t) {
		rodArm.xRot = -0.95f + (float) Math.sin(t * 0.06 + seed) * 0.05f;
		rodArm.zRot = 0.12f * side;
		freeArm.xRot = -0.35f + (float) Math.sin(t * 0.06 + 1.3 + seed) * 0.06f;
		freeArm.zRot = -0.08f * side;
		model.body.xRot = 0.10f;
		model.body.yRot = 0.12f * side;
		model.head.xRot = 0.18f;
		model.head.yRot = 0.15f * side;
	}

	private static void applyBite(final HumanoidModel<?> model, final ModelPart rodArm,
			final ModelPart freeArm, final float side, final int biteTicks) {
		float decay = (float) Math.exp(-biteTicks / 22.0f);
		float pulse = decay * Math.max(0.0f, (float) Math.sin(biteTicks * 0.85));
		rodArm.xRot = -0.95f - 0.45f * pulse;
		rodArm.zRot = (0.12f - 0.20f * pulse) * side;
		freeArm.xRot = -0.35f - 0.1f * pulse;
		model.body.xRot = 0.16f + 0.08f * pulse;
		model.head.xRot = 0.28f + 0.08f * pulse;
	}

	private static boolean isLocalFishing() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft != null && minecraft.player != null && minecraft.player.fishing != null;
	}

	private static float lerp(final float a, final float b, final float t) {
		return a + (b - a) * t;
	}

	private static float easeOut(final float t) {
		float clamped = Math.max(0.0f, Math.min(1.0f, t));
		return 1.0f - (1.0f - clamped) * (1.0f - clamped) * (1.0f - clamped);
	}
}
