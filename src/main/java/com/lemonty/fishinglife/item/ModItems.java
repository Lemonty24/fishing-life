package com.lemonty.fishinglife.item;

import com.lemonty.fishinglife.FishingLife;
import com.lemonty.fishinglife.entity.ModEntities;
import com.lemonty.fishinglife.fishing.FishConfig;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Item Fishing Life: 6 ikan mentah/matang, sampah plastik, koin, 4 joran
// bertier, dan spawn egg Fisherman. Semua model/tekstur orisinal buatan
// Lemonty24 (dihasilkan via skrip dari palet warna sendiri).
public final class ModItems {
	public static Item COIN_GOLD;
	public static Item COIN_SILVER;
	public static Item COIN_COPPER;
	public static Item COIN_DIAMOND;
	public static Item COIN_EMERALD;

	// Katalog ikan baru (23 spesies, tier 1-6). Urutan = urutan registry
	// FishConfig.DEFAULTS dan indeks jurnal/quest. Data tier/berat/harga
	// ada di FishConfig (hardcoded + config/fishing_life/fish.json).
	public static final List<String> SPECIES_IDS = List.of(
			"redfin_pickerel", "black_crappie", "largemouth_bass",
			"walleye", "northern_snakehead", "lake_trout", "atlantic_salmon",
			"african_tigerfish", "skipjack_tuna", "albacore_tuna", "barracuda",
			"nile_perch", "blacktip_reef_shark", "dogtooth_tuna", "sturgeon", "giant_grouper",
			"swordfish", "bluefin_tuna", "blue_marlin", "mola_mola",
			"great_white_shark", "whale_shark", "blue_whale");
	public static final List<Item> FISH_RAW = new ArrayList<>();
	public static final List<Item> FISH_COOKED = new ArrayList<>();
	public static final Map<String, Item> RAW_BY_ID = new LinkedHashMap<>();
	public static final Map<String, Item> COOKED_BY_ID = new LinkedHashMap<>();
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

	// Trofi tangkapan legendaris (tier 6): menyertai setiap tangkapan bos.
	// Item ikan legendaris lama dihapus; tier 6 kini ikan sungguhan
	// (great_white_shark, whale_shark, blue_whale).
	public static Item LEGENDARY_TROPHY;
	public static Item LANDING_NET;

	public static Item FISHERMAN_SPAWN_EGG;

	private ModItems() {
	}

	private static Item register(String path, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FishingLife.id(path));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(props.setId(key)));
	}

	// Varian untuk joran kustom: luckBonus = bonus luck kail permanen,
	// lureReduction = pengurang tick tunggu gigitan (dibatasi min 20 tick).
	private static CustomRodItem registerRod(String path, Item.Properties props, int luckBonus, int lureReduction, int rodLevel) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FishingLife.id(path));
		return Registry.register(BuiltInRegistries.ITEM, key,
				new CustomRodItem(props.setId(key), luckBonus, lureReduction, rodLevel));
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

		// Ikan katalog baru: nilai makanan per tier (mentah T1..T6,
		// matang lebih tinggi). Tier dari FishConfig (config dapat mengubah
		// tier, makanan mengikuti nilai efektif saat registrasi).
		int[] rawNutByTier = {1, 2, 2, 3, 3, 4};
		float[] rawSatByTier = {0.3f, 0.3f, 0.3f, 0.4f, 0.4f, 0.5f};
		int[] cookedNutByTier = {4, 6, 6, 8, 8, 10};
		float[] cookedSatByTier = {0.5f, 0.5f, 0.5f, 0.6f, 0.6f, 0.9f};
		for (int i = 0; i < SPECIES_IDS.size(); i++) {
			String id = SPECIES_IDS.get(i);
			FishConfig.SpeciesDef def = FishConfig.byId(id);
			int tier = def != null ? def.tier() : FishConfig.DEFAULTS.get(i).tier();
			int t = Math.max(0, Math.min(5, tier - 1));
			Rarity rarity = tier >= 6 ? Rarity.EPIC : tier >= 4 ? Rarity.RARE : Rarity.COMMON;
			int stack = tier >= 6 ? 16 : 64;
			Item raw = register("raw_" + id, new Item.Properties()
					.stacksTo(stack)
					.rarity(rarity)
					.food(new FoodProperties.Builder()
							.nutrition(rawNutByTier[t])
							.saturationModifier(rawSatByTier[t])
							.build()));
			Item cooked = register("cooked_" + id, new Item.Properties()
					.stacksTo(stack)
					.rarity(rarity)
					.food(new FoodProperties.Builder()
							.nutrition(cookedNutByTier[t])
							.saturationModifier(cookedSatByTier[t])
							.build()));
			FISH_RAW.add(raw);
			FISH_COOKED.add(cooked);
			RAW_BY_ID.put(id, raw);
			COOKED_BY_ID.put(id, cooked);
		}
		PLASTIC_SCRAP = register("plastic_scrap", new Item.Properties().stacksTo(64));

		LEGENDARY_TROPHY = register("legendary_trophy", new Item.Properties()
				.stacksTo(16)
				.rarity(Rarity.EPIC));
		LANDING_NET = register("landing_net", new Item.Properties().stacksTo(8));

		// Level joran (tier ikan yang boleh muncul): regular 5 (T2),
		// regular upgraded 10 (T3), kings blue 14, kings upgraded 18 (T4),
		// blue dragon 22, blue upgraded 28 (T5), golden 34,
		// golden upgraded 40 (T6). Joran vanilla = 1 (helper tarafnya di
		// CustomRodItem.rodLevelOf).
		KINGS_BLUE_ROD = registerRod("kings_blue_rod", new Item.Properties()
				.durability(512).rarity(Rarity.EPIC), 2, 40, 14);
		REGULAR_ROD = registerRod("regular_rod", new Item.Properties()
				.durability(256).rarity(Rarity.RARE), 1, 20, 5);
		BLUE_DRAGON_ROD = registerRod("blue_dragon_rod", new Item.Properties()
				.durability(768).rarity(Rarity.EPIC), 2, 50, 22);
		GOLDEN_DRAGON_ROD = registerRod("golden_dragon_rod", new Item.Properties()
				.durability(1024).rarity(Rarity.EPIC), 3, 60, 34);
		REGULAR_ROD_UPGRADED = registerRod("regular_rod_upgraded", new Item.Properties()
				.durability(384).rarity(Rarity.RARE), 2, 40, 10);
		KINGS_BLUE_ROD_UPGRADED = registerRod("kings_blue_rod_upgraded", new Item.Properties()
				.durability(768).rarity(Rarity.EPIC), 3, 60, 18);
		BLUE_DRAGON_ROD_UPGRADED = registerRod("blue_dragon_rod_upgraded", new Item.Properties()
				.durability(1152).rarity(Rarity.EPIC), 3, 75, 28);
		GOLDEN_DRAGON_ROD_UPGRADED = registerRod("golden_dragon_rod_upgraded", new Item.Properties()
				.durability(1536).rarity(Rarity.EPIC), 4, 90, 40);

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
						out.accept(LEGENDARY_TROPHY);
				out.accept(LANDING_NET);
						out.accept(FISHERMAN_SPAWN_EGG);
						out.accept(com.lemonty.fishinglife.block.ModBlocks.RECYCLE_BLOCK_ITEM);
						out.accept(com.lemonty.fishinglife.block.ModBlocks.AQUARIUM_ITEM);
					})
					.build());
	}

	// --- Helper spesies ---
	public static Item rawItem(final String speciesId) {
		return RAW_BY_ID.get(speciesId);
	}

	public static Item cookedItem(final String speciesId) {
		return COOKED_BY_ID.get(speciesId);
	}

	public static int indexOfSpecies(final String speciesId) {
		return SPECIES_IDS.indexOf(speciesId);
	}

	// Species id dari item mentah; null bila item bukan ikan mentah kustom
	// (termasuk id/item lama tak dikenal — pemanggil wajib skip + log).
	public static String speciesIdOf(final Item item) {
		for (Map.Entry<String, Item> e : RAW_BY_ID.entrySet()) {
			if (e.getValue() == item) {
				return e.getKey();
			}
		}
		return null;
	}
}
