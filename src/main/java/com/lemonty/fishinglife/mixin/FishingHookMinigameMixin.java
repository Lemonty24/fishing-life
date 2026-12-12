package com.lemonty.fishinglife.mixin;

import com.lemonty.fishinglife.fishing.FishingMinigameManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Dukungan vanilla untuk FishingMinigameManager:
// - tick HEAD: bekukan nibble/biting selama sesi aktif supaya jendela gigitan
//   vanilla (~1–2 detik) tidak kedaluwarsa sebelum pemain menyelesaikan
//   progress. catchingFish mengurangi nibble 1/tick; di-reset ke 30 tiap tick.
// - retrieve HEAD: batalkan retrieve prematur selama sesi (klik kanan saat
//   itu artinya "reeling", bukan menarik kail). Sukses minigame melepas sesi
//   lebih dulu lalu memanggil retrieve normal (loot + XP vanilla jalan).
// - shouldStopFishing HEAD: vanilla 26.2 memeriksa identitas persis
//   Items.FISHING_ROD (bytecode terverifikasi) — joran kustom (turunan
//   FishingRodItem) selalu dianggap "tidak memegang joran" dan kailnya
//   dibuang dalam 1 tick. Shim ini mengembalikan false bila pemain memegang
//   FishingRodItem apa pun dalam jangkauan 1024, sisanya perilaku vanilla.
@Mixin(FishingHook.class)
public abstract class FishingHookMinigameMixin {

	@Inject(method = "tick", at = @At("HEAD"))
	private void fishinglife$freezeBite(final CallbackInfo ci) {
		FishingMinigameManager.freezeHook((FishingHook) (Object) this);
	}

	@Inject(method = "shouldStopFishing", at = @At("HEAD"), cancellable = true)
	private void fishinglife$allowCustomRod(final Player player,
			final CallbackInfoReturnable<Boolean> cir) {
		FishingHook hook = (FishingHook) (Object) this;
		if (player != null && player.canInteractWithLevel()
				&& (player.getMainHandItem().getItem() instanceof FishingRodItem
					|| player.getOffhandItem().getItem() instanceof FishingRodItem)
				&& hook.distanceToSqr(player) <= 1024.0D) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
	private void fishinglife$blockPrematureRetrieve(final ItemStack stack,
			final CallbackInfoReturnable<Integer> cir) {
		if (FishingMinigameManager.isHookInSession((FishingHook) (Object) this)) {
			cir.setReturnValue(0);
		}
	}
}
