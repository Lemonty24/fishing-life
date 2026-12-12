package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.item.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

// Turnamen mancing v0.4: event 10 menit (12000 tick) yang dimulai dari
// Fisherman (sneak + pegang joran + klik kanan). Setiap ikan yang tercatat
// jurnal memberi poin (ukuran/15, shiny +15, legendaris +100); bergabung
// otomatis saat tangkapan pertama. Selesai: 3 besar menerima koin.
public final class FishingTournamentManager {
	private static final int DURATION_TICKS = 12000;
	private static final int LEGENDARY_POINTS = 100;
	private static final int SHINY_POINTS = 15;

	private FishingTournamentManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(FishingTournamentManager::onServerTick);
	}

	// Interaksi Fisherman: mulai turnamen baru atau tampilkan status.
	public static void interact(final ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		FishingTournamentState state = FishingTournamentState.obtain(serverLevel);
		int now = (int) serverLevel.getGameTime();
		if (state.active()) {
			int seconds = Math.max(0, (state.endTick() - now) / 20);
			player.sendOverlayMessage(Component.translatable(
					"message.fishing_life.tournament.status_active",
					seconds, state.points(player.getUUID())).withStyle(ChatFormatting.AQUA));
			return;
		}
		state.start(now + DURATION_TICKS);
		Component message = Component.translatable("message.fishing_life.tournament.started")
				.withStyle(ChatFormatting.GOLD);
		for (ServerPlayer online : serverLevel.getServer().getPlayerList().getPlayers()) {
			online.sendSystemMessage(message);
		}
	}

	// Poin dari satu tangkapan jurnal (dipanggil FishingMinigameManager).
	public static void addPoints(final ServerPlayer player, final int fishSizeCm, final boolean shiny) {
		addPoints(player, Math.max(1, fishSizeCm / 15) + (shiny ? SHINY_POINTS : 0));
	}

	public static void addLegendaryPoints(final ServerPlayer player) {
		addPoints(player, LEGENDARY_POINTS);
	}

	private static void addPoints(final ServerPlayer player, final int pts) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		FishingTournamentState state = FishingTournamentState.obtain(serverLevel);
		if (state.active()) {
			state.addPoints(player.getUUID(), pts);
		}
	}

	private static void onServerTick(final MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level == null) {
			return;
		}
		FishingTournamentState state = FishingTournamentState.obtain(level);
		if (!state.active() || (int) level.getGameTime() < state.endTick()) {
			return;
		}
		finish(server, state);
	}

	private static void finish(final MinecraftServer server, final FishingTournamentState state) {
		List<Map.Entry<UUID, Integer>> standings = state.standings();
		state.clear();
		// Pengumuman hasil ke semua pemain daring.
		for (ServerPlayer online : server.getPlayerList().getPlayers()) {
			online.sendSystemMessage(Component.translatable(
					"message.fishing_life.tournament.finished").withStyle(ChatFormatting.GOLD));
		}
		for (int i = 0; i < Math.min(3, standings.size()); i++) {
			Map.Entry<UUID, Integer> entry = standings.get(i);
			ServerPlayer winner = server.getPlayerList().getPlayer(entry.getKey());
			String name = winner != null ? winner.getName().getString() : entry.getKey().toString();
			Component line = Component.translatable("message.fishing_life.tournament.result",
					i + 1, name, entry.getValue()).withStyle(ChatFormatting.YELLOW);
			for (ServerPlayer online : server.getPlayerList().getPlayers()) {
				online.sendSystemMessage(line);
			}
			if (winner != null) {
				// Hadiah: juara 1 = 10 koin emas, 2 = 10 perak, 3 = 10 tembaga.
				ItemStack reward = new ItemStack(switch (i) {
					case 0 -> ModItems.COIN_GOLD;
					case 1 -> ModItems.COIN_SILVER;
					default -> ModItems.COIN_COPPER;
				}, 10);
				if (!winner.getInventory().add(reward)) {
					winner.drop(reward, false);
				}
			}
		}
	}
}
