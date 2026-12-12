package com.lemonty.fishinglife.entity;

import com.lemonty.fishinglife.FishingLife;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.villager.Villager;

// Hanya Fisherman di Fishing Life v0.1 (satu villager pedagang ikan).
public final class ModEntities {
	public static EntityType<FishermanEntity> FISHERMAN;

	private ModEntities() {
	}

	public static void register() {
		final Identifier fishermanId = FishingLife.id("fisherman");
		final ResourceKey<EntityType<?>> fishermanKey = ResourceKey.create(Registries.ENTITY_TYPE, fishermanId);
		FISHERMAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, fishermanKey,
			EntityType.Builder.of(FishermanEntity::new, MobCategory.MISC)
				.sized(0.6F, 1.95F)
				.clientTrackingRange(8)
				.updateInterval(2)
				.build(fishermanKey));
		FabricDefaultAttributeRegistry.register(FISHERMAN, Villager.createAttributes());
		FishingLife.LOGGER.info("Fisherman entity registered: {}", fishermanId);
	}
}
