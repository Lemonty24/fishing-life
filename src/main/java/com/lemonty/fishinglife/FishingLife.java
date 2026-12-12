package com.lemonty.fishinglife;

import com.lemonty.fishinglife.block.ModBlocks;
import com.lemonty.fishinglife.entity.ModEntities;
import com.lemonty.fishinglife.fishing.FishConfig;
import com.lemonty.fishinglife.fishing.FishingMechanicsConfig;
import com.lemonty.fishinglife.fishing.FishermanManager;
import com.lemonty.fishinglife.fishing.FishingMinigameManager;
import com.lemonty.fishinglife.fishing.FishingTournamentManager;
import com.lemonty.fishinglife.item.ModItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Fishing Life: mod memancing orisinal (ikan, joran bertier, minigame,
// pedagang Fisherman, daur ulang plastik). Konten & kode dibuat sendiri
// oleh Lemonty24; tidak memakai aset/kode pihak ketiga mana pun.
public class FishingLife implements ModInitializer {
	public static final String MOD_ID = "fishing_life";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// ModEntities sebelum ModItems (spawn egg mereferensikannya),
		// ModBlocks sebelum ModItems (tab kreatif memakai item blok recycle).
		ModEntities.register();
		ModBlocks.register();
		// Data ikan (tier/berat/harga/spawn/lokasi) dari config JSON bila
		// ada, sebelum item ikan didaftarkan memakai data efektifnya.
		FishConfig.load();
		FishingMechanicsConfig.load();
		ModItems.register();
		FishingMinigameManager.register();
		FishingTournamentManager.register();
		FishermanManager.register();
		LOGGER.info("Fishing Life loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
