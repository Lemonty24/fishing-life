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
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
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
		// /fishinglife debug [player] — status sesi minigame di chat
		// (butuh permission level 2 / gamemaster).
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("fishinglife")
				.requires(source -> source.permissions()
						.hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
				.then(Commands.literal("debug")
					.executes(context -> {
						ServerPlayer self = context.getSource().getPlayerOrException();
						context.getSource().sendSuccess(
								() -> Component.literal(FishingMinigameManager.debugInfo(self)), false);
						return 1;
					})
					.then(Commands.argument("player", EntityArgument.player())
						.executes(context -> {
							ServerPlayer target = EntityArgument.getPlayer(context, "player");
							context.getSource().sendSuccess(
									() -> Component.literal(FishingMinigameManager.debugInfo(target)), false);
							return 1;
						})))));
		LOGGER.info("Fishing Life loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
