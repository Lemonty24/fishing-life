package com.lemonty.fishinglife.client.mixin;

import com.lemonty.fishinglife.client.ClientFishing;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Drag mancing (Fishing Planet style) pakai roda mouse: roda ke atas
// menaikkan drag (tension turun, ikan dapat jarak), ke bawah melonggarkan.
// Hanya saat fase fight (state 2) supaya scroll inventaris/hotbar normal
// di luar fight tidak terganggu.
@Mixin(MouseHandler.class)
public class MouseWheelDragMixin {
	@Inject(method = "onScroll", at = @At("HEAD"))
	private void fishinglife$dragOnScroll(final long window, final double horizontal, final double vertical,
			final CallbackInfo ci) {
		if (ClientFishing.active() && ClientFishing.state() == 2) {
			ClientFishing.adjustDrag((float) vertical * 0.1f);
		}
	}
}
