package com.lemonty.fishinglife.block;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

// Blok kustom Recycle Block (daur ulang plastic_scrap -> koin copper).
public final class ModBlocks {
	public static Block RECYCLE_BLOCK;
	public static Item RECYCLE_BLOCK_ITEM;

	private ModBlocks() {
	}

	public static void register() {
		final Identifier id = FishingLife.id("recycle_block");
		final ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
		RECYCLE_BLOCK = Registry.register(BuiltInRegistries.BLOCK, blockKey, new RecycleBlock(
				net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
						.setId(blockKey)
						.mapColor(net.minecraft.world.level.material.MapColor.COLOR_GREEN)
						.strength(2.0F, 6.0F)
						.sound(net.minecraft.world.level.block.SoundType.METAL)
						.requiresCorrectToolForDrops()));
		final ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
		RECYCLE_BLOCK_ITEM = Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(RECYCLE_BLOCK, new Item.Properties().setId(itemKey).stacksTo(64)));
		FishingLife.LOGGER.info("Recycle Block registered: {}", id);
	}
}
