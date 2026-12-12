package com.lemonty.fishinglife.mixin;

import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Akses state kail untuk FishingMinigameManager. Nama field terverifikasi
// javap 26.2 (semua int/boolean, aman diakses): biting, nibble,
// timeUntilLured, timeUntilHooked. currentState (enum package-private)
// TIDAK diakses — accessor-nya pernah gagal (InvalidAccessorException).
@Mixin(FishingHook.class)
public interface FishingHookAccessor {
	@Accessor("biting")
	boolean fishinglife$isBiting();

	@Accessor("biting")
	void fishinglife$setBiting(boolean biting);

	@Accessor("nibble")
	void fishinglife$setNibble(int nibble);

	@Accessor("timeUntilLured")
	void fishinglife$setTimeUntilLured(int timeUntilLured);

	@Accessor("timeUntilHooked")
	void fishinglife$setTimeUntilHooked(int timeUntilHooked);
}
