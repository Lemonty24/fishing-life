package com.lemonty.fishinglife.client.mixin;

import com.lemonty.fishinglife.client.FishingPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Pose third-person prosedural saat memancing. Setelah setupAnim vanilla
// selesai, FishingPose menimpa rotasi lengan/badan/kepala sesuai fase
// (charge/cast/wait/bite/reel/caught/fail) untuk pemain pemegang joran.
@Mixin(HumanoidModel.class)
public abstract class HumanoidFishingPoseMixin {

	@Inject(method = "setupAnim", at = @At("TAIL"))
	private void fishinglife$applyFishingPose(final HumanoidRenderState state, final CallbackInfo ci) {
		FishingPose.apply((HumanoidModel<?>) (Object) this, state);
	}
}
