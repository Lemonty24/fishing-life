package com.lemonty.fishinglife.item;

import com.lemonty.fishinglife.FishingLife;
import com.lemonty.fishinglife.entity.ModEntities;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.List;

// Item Fishing Life: 6 ikan mentah/matang, sampah plastik, koin, 4 joran
// bertier, dan spawn egg Fisherman. Semua model/tekstur orisinal buatan
// Lemonty24 (dihasilkan via skrip dari palet warna sendiri).
public final class ModItems {
	public static Item COIN_GOLD;
	public static Item COIN_SILVER;
	public static Item COIN_COPPER;
	public static Item COIN_DIAMOND;
	public static Item COIN_EMERALD;

	// Indeks array = urutan berat loot (sarden umum ... eel langka).
	public static final List<Item> FISH_RAW = new ArrayList<>();
	public static final List<Item> FISH_COOKED = new ArrayList<>();
	public static Item PLASTIC_SCRAP;

	public static Item KINGS_BLUE_ROD;
	public static Item REGULAR_ROD;
	public static Item BLUE_DRAGON_ROD;
	public static Item GOLDEN_DRAGON_ROD;
	// Varian upgraded (rod + Rod Upgrade Kit): lebih awet & luck/lure lebih baik.
	public static Item KINGS_BLUE_ROD_UPGRADED;
	public static Item REGULAR_ROD_UPGRADED;
	public static Item BLUE_DRAGON_ROD_UPGRADED;
	public static Item GOLDEN_DRAGON_ROD_UPGRADED;

	// Umpan (dipakai otomatis saat melempar joran kustom dari tangan satunya).
	public static Item WORM_BAIT;
	public static Item SHRIMP_BAIT;
	public static Item GOLDEN_BAIT;

	public static Item ROD_UPGRADE_KIT;
	public static Item FISH_JOURNAL;

	// Ikan legendaris bos (v0.4): hanya dari minigame bos di spot hebat,
	// bukan bagian loot tabel biasa. Trofi menyertai setiap tangkapan.
	public static Item LEGENDARY_FISH;
	public static Item LEGENDARY_FISH_COOKED;
	public static Item LEGENDARY_TROPHY;

	public static Item FISHERMAN_SPAWN_EGG;

	private ModItems() {
	}

	private static Item register(String path, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FishingLife.id(path));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(props.setId(key)));
	}

	// Varian untuk joran kustom: luckBonus = bonus luck kail permanen,
	// lureReduction = pengurang tick tunggu gigitan (dibatasi min 20 tick).
	private static CustomRodItem registerRod(String path, Item.Properties props, int luckBonus, int lureReduction) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FishingLife.id(path));
		return Registry.register(BuiltInRegistries.ITEM, key,
				new CustomRodItem(props.setId(key), luckBonus, lureReduction));
	}

	private static FishJournalItem registerJournal(String path, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FishingLife.id(path));
		return Registry.register(BuiltInRegistries.ITEM, key,
				new FishJournalItem(props.setId(key)));
	}

	private static SpawnEggItem registerSpawnEgg(String path, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FishingLife.id(path));
		return Registry.register(BuiltInRegistries.ITEM, key, new SpawnEggItem(props.setId(key)));
	}

	public static void register() {
		COIN_GOLD = register("coin_gold", new Item.Properties().stacksTo(64));
		COIN_SILVER = register("coin_silver", new Item.Properties().stacksTo(64));
		COIN_COPPER = register("coin_copper", new Item.Properties().stacksTo(64));
		COIN_DIAMOND = register("coin_diamond", new Item.Properties().stacksTo(64));
		COIN_EMERALD = register("coin_emerald", new Item.Properties().stacksTo(64));

		// 0..5 ikan umum; 6..9 ikan khas bioma v0.3 (trout sungai, clownfish
		// laut hangat, mudfish rawa, icefish perairan beku).
		String[] fishNames = {"sardine", "bass", "catfish", "snapper", "tuna", "eel",
				"trout", "clownfish", "mudfish", "icefish"};
		int[] rawNut = {1, 2, 2, 2, 3, 2, 2, 1, 2, 2};
		float[] rawSat = {0.1f, 0.3f, 0.3f, 0.3f, 0.4f, 0.3f, 0.3f, 0.2f, 0.3f, 0.3f};
		int[] cookedNut = {4, 6, 6, 6, 8, 7, 6, 4, 6, 6};
		float[] cookedSat = {0.35f, 0.5f, 0.5f, 0.5f, 0.7f, 0.6f, 0.5f, 0.4f, 0.5f, 0.5f};
		for (int i = 0; i < fishNames.length; i++) {
			final int idx = i;
			FISH_RAW.add(register("raw_" + fishNames[i], new Item.Properties()
					.stacksTo(64)
					.food(new FoodProperties.Builder()
							.nutrition(rawNut[idx])
							.saturationModifier(rawSat[idx])
							.build())));
			FISH_COOKED.add(register("cooked_" + fishNames[i], new Item.Properties()
					.stacksTo(64)
					.food(new FoodProperties.Builder()
							.nutrition(cookedNut[idx])
							.saturationModifier(cookedSat[idx])
							.build())));
		}
		PLASTIC_SCRAP = register("plastic_scrap", new Item.Properties().stacksTo(64));

		LEGENDARY_FISH = register("raw_legendary_fish", new Item.Properties()
				.stacksTo(16)
				.rarity(Rarity.EPIC)
				.food(new FoodProperties.Builder()
						.nutrition(4)
						.saturationModifier(0.5f)
						.build()));
		LEGENDARY_FISH_COOKED = register("cooked_legendary_fish", new Item.Properties()
				.stacksTo(16)
				.rarity(Rarity.EPIC)
				.food(new FoodProperties.Builder()
						.nutrition(10)
						.saturationModifier(0.9f)
						.build()));
		LEGENDARY_TROPHY = register("legendary_trophy", new Item.Properties()
				.stacksTo(16)
				.rarity(Rarity.EPIC));

		KINGS_BLUE_ROD = registerRod("kings_blue_rod", new Item.Properties()
				.durability(512).rarity(Rarity.EPIC), 2, 40);
		REGULAR_ROD = registerRod("regular_rod", new Item.Properties()
				.durability(256).rarity(Rarity.RARE), 1, 20);
		BLUE_DRAGON_ROD = registerRod("blue_dragon_rod", new Item.Properties()
				.durability(768).rarity(Rarity.EPIC), 2, 50);
		GOLDEN_DRAGON_ROD = registerRod("golden_dragon_rod", new Item.Properties()
				.durability(1024).rarity(Rarity.EPIC), 3, 60);
		REGULAR_ROD_UPGRADED = registerRod("regular_rod_upgraded", new Item.Properties()
				.durability(384).rarity(Rarity.RARE), 2, 40);
		KINGS_BLUE_ROD_UPGRADED = registerRod("kings_blue_rod_upgraded", new Item.Properties()
				.durability(768).rarity(Rarity.EPIC), 3, 60);
		BLUE_DRAGON_ROD_UPGRADED = registerRod("blue_dragon_rod_upgraded", new Item.Properties()
				.durability(1152).rarity(Rarity.EPIC), 3, 75);
		GOLDEN_DRAGON_ROD_UPGRADED = registerRod("golden_dragon_rod_upgraded", new Item.Properties()
				.durability(1536).rarity(Rarity.EPIC), 4, 90);

		WORM_BAIT = register("worm_bait", new Item.Properties().stacksTo(64));
		SHRIMP_BAIT = register("shrimp_bait", new Item.Properties().stacksTo(64));
		GOLDEN_BAIT = register("golden_bait", new Item.Properties().stacksTo(64));
		ROD_UPGRADE_KIT = register("rod_upgrade_kit", new Item.Properties().stacksTo(16));
		FISH_JOURNAL = registerJournal("fish_journal", new Item.Properties().stacksTo(1));

		FISHERMAN_SPAWN_EGG = registerSpawnEgg("fisherman_spawn_egg",
				new Item.Properties().spawnEgg(ModEntities.FISHERMAN));

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, FishingLife.id("main"),
				net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.fishing_life.main"))
					.icon(() -> new net.minecraft.world.item.ItemStack(KINGS_BLUE_ROD))
					.displayItems((params, out) -> {
						out.accept(COIN_GOLD);
						out.accept(COIN_SILVER);
						out.accept(COIN_COPPER);
						out.accept(COIN_DIAMOND);
						out.accept(COIN_EMERALD);
						for (Item fish : FISH_RAW) {
							out.accept(fish);
						}
						for (Item fish : FISH_COOKED) {
							out.accept(fish);
						}
						out.accept(PLASTIC_SCRAP);
						out.accept(KINGS_BLUE_ROD);
						out.accept(REGULAR_ROD);
						out.accept(BLUE_DRAGON_ROD);
						out.accept(GOLDEN_DRAGON_ROD);
						out.accept(REGULAR_ROD_UPGRADED);
						out.accept(KINGS_BLUE_ROD_UPGRADED);
						out.accept(BLUE_DRAGON_ROD_UPGRADED);
						out.accept(GOLDEN_DRAGON_ROD_UPGRADED);
						out.accept(WORM_BAIT);
						out.accept(SHRIMP_BAIT);
						out.accept(GOLDEN_BAIT);
						out.accept(ROD_UPGRADE_KIT);
						out.accept(FISH_JOURNAL);
						out.accept(LEGENDARY_FISH);
						out.accept(LEGENDARY_FISH_COOKED);
						out.accept(LEGENDARY_TROPHY);
						out.accept(FISHERMAN_SPAWN_EGG);
						out.accept(com.lemonty.fishinglife.block.ModBlocks.RECYCLE_BLOCK_ITEM);
						out.accept(com.lemonty.fishinglife.block.ModBlocks.AQUARIUM_ITEM);
					})
					.build());
	}
}
