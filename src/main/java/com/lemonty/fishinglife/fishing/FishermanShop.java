package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.block.ModBlocks;
import com.lemonty.fishinglife.item.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

// Katalog Fisherman: beli hasil tangkapan & plastik pemain dengan koin,
// jual perlengkapan mancing.
// xp 0 supaya villager tidak level-up.
public final class FishermanShop {
	private static final int MAX_USES = 64;

	private FishermanShop() {
	}

	private static MerchantOffer sell(final Item from, final int fromCount, final Item coin, final int coinCount) {
		return new MerchantOffer(new ItemCost(from, fromCount), new ItemStack(coin, coinCount), MAX_USES, 0, 0.0F);
	}

	private static MerchantOffer buy(final Item coin, final int coinCount, final ItemStack result) {
		return new MerchantOffer(new ItemCost(coin, coinCount), result, MAX_USES, 0, 0.0F);
	}

	private static MerchantOffer buy(final Item coin, final int coinCount, final Item result, final int resultCount) {
		return buy(coin, coinCount, new ItemStack(result, resultCount));
	}

	// TODO balancing: denominasi koin dari base_price memakai skala
	// copper=1, silver=10, gold=100, diamond=1000, emerald=10000 dan
	// mengambil denominasi terbesar yang masih <= harga (jumlah 1-64).
	// Perlu diuji ulang di game — ikan tier tinggi bisa jadi terlalu
	// murah/mahal dibanding ekonomi koin saat ini.
	private static MerchantOffer sellByPrice(final Item from, final int price) {
		final Item coin;
		final int value;
		if (price >= 10000) {
			coin = ModItems.COIN_EMERALD;
			value = 10000;
		} else if (price >= 1000) {
			coin = ModItems.COIN_DIAMOND;
			value = 1000;
		} else if (price >= 100) {
			coin = ModItems.COIN_GOLD;
			value = 100;
		} else if (price >= 10) {
			coin = ModItems.COIN_SILVER;
			value = 10;
		} else {
			coin = ModItems.COIN_COPPER;
			value = 1;
		}
		int count = Math.max(1, Math.min(64, price / Math.max(1, value)));
		return sell(from, 1, coin, count);
	}

	public static MerchantOffers buildOffers() {
		final MerchantOffers offers = new MerchantOffers();
		// Jual ikan mentah semua spesies baru (1 ekor -> koin sesuai base_price).
		for (FishConfig.SpeciesDef def : FishConfig.all()) {
			offers.add(sellByPrice(ModItems.rawItem(def.id()), def.basePrice()));
		}
		// Jual ikan matang untuk tier >= 4 (harga sama dengan mentahnya).
		for (FishConfig.SpeciesDef def : FishConfig.all()) {
			if (def.tier() >= 4) {
				offers.add(sellByPrice(ModItems.cookedItem(def.id()), def.basePrice()));
			}
		}
		// Jual sampah plastik (didaur ulang Fisherman; blok Recycle memberi copper juga)
		offers.add(sell(ModItems.PLASTIC_SCRAP, 16, ModItems.COIN_COPPER, 3));
		offers.add(sell(Items.STRING, 8, ModItems.COIN_COPPER, 1));
		// Beli perlengkapan & makanan
		offers.add(buy(ModItems.COIN_COPPER, 8, Items.FISHING_ROD, 1));
		offers.add(buy(ModItems.COIN_COPPER, 4, Items.BREAD, 1));
		offers.add(buy(ModItems.COIN_SILVER, 6, ModItems.rawItem("largemouth_bass"), 4));
		offers.add(buy(ModItems.COIN_SILVER, 12, ModItems.cookedItem("largemouth_bass"), 4));
		offers.add(buy(ModItems.COIN_SILVER, 16, Items.COOKED_BEEF, 2));
		offers.add(buy(ModItems.COIN_SILVER, 8, ModItems.REGULAR_ROD, 1));
		offers.add(buy(ModItems.COIN_GOLD, 16, ModItems.KINGS_BLUE_ROD, 1));
		offers.add(buy(ModItems.COIN_GOLD, 24, ModItems.BLUE_DRAGON_ROD, 1));
		offers.add(buy(ModItems.COIN_DIAMOND, 2, ModItems.GOLDEN_DRAGON_ROD, 1));
		offers.add(buy(ModItems.COIN_DIAMOND, 32, ModBlocks.RECYCLE_BLOCK_ITEM, 1));
		// Perlengkapan v0.2: umpan, kit upgrade, jurnal, rod upgraded.
		offers.add(buy(ModItems.COIN_COPPER, 2, ModItems.WORM_BAIT, 4));
		offers.add(buy(ModItems.COIN_COPPER, 4, ModItems.SHRIMP_BAIT, 2));
		offers.add(buy(ModItems.COIN_GOLD, 1, ModItems.GOLDEN_BAIT, 1));
		offers.add(buy(ModItems.COIN_GOLD, 2, ModItems.ROD_UPGRADE_KIT, 1));
		offers.add(buy(ModItems.COIN_SILVER, 1, ModItems.FISH_JOURNAL, 1));
		offers.add(buy(ModItems.COIN_GOLD, 30, ModItems.REGULAR_ROD_UPGRADED, 1));
		offers.add(buy(ModItems.COIN_DIAMOND, 4, ModItems.KINGS_BLUE_ROD_UPGRADED, 1));
		offers.add(buy(ModItems.COIN_DIAMOND, 6, ModItems.BLUE_DRAGON_ROD_UPGRADED, 1));
		offers.add(buy(ModItems.COIN_EMERALD, 2, ModItems.GOLDEN_DRAGON_ROD_UPGRADED, 1));
		return offers;
	}
}
