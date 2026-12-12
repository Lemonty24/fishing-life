package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

// Quest Fisherman: klik kanan (sneak) pada Fisherman untuk minta/menyetor
// quest. Quest = tangkap N ikan jenis tertentu (dihitung dari jurnal
// FishingCollectionState, indeks registry baru 0-22); hadiah koin sesuai
// tier ikan. Pemilihan spesies tertimbang spawn_weight (FishConfig),
// kebutuhan & hadiah mengikuti tier.
public final class FishermanQuest {
	// Kebutuhan tangkapan per tier 1..6 (tier tinggi lebih sedikit karena
	// ikan sulit ditemukan): indeks array = tier-1.
	private static final int[] NEEDED_BY_TIER = {8, 6, 4, 3, 2, 1};
	// Jumlah koin hadiah per tier (indeks = tier-1).
	private static final int[] REWARD_COUNT_BY_TIER = {2, 3, 2, 3, 3, 3};

	private FishermanQuest() {
	}

	public static Component fishName(final int fishIdx) {
		String id = FishConfig.idAt(fishIdx);
		return Component.translatable("item.fishing_life.raw_" + (id == null ? "redfin_pickerel" : id));
	}

	private static int tierOf(final int fishIdx) {
		FishConfig.SpeciesDef def = FishConfig.byId(FishConfig.idAt(fishIdx));
		return def == null ? 1 : def.tier();
	}

	private static int neededFor(final int fishIdx) {
		return NEEDED_BY_TIER[Math.max(0, Math.min(NEEDED_BY_TIER.length - 1, tierOf(fishIdx) - 1))];
	}

	private static int rewardCountFor(final int fishIdx) {
		return REWARD_COUNT_BY_TIER[Math.max(0, Math.min(REWARD_COUNT_BY_TIER.length - 1, tierOf(fishIdx) - 1))];
	}

	public static Item rewardCoin(final int fishIdx) {
		return switch (tierOf(fishIdx)) {
			case 1, 2 -> ModItems.COIN_SILVER;
			case 3, 4 -> ModItems.COIN_GOLD;
			case 5 -> ModItems.COIN_DIAMOND;
			default -> ModItems.COIN_EMERALD;
		};
	}

	public static Component coinName(final int fishIdx) {
		return Component.translatable("item.fishing_life." + switch (tierOf(fishIdx)) {
			case 1, 2 -> "coin_silver";
			case 3, 4 -> "coin_gold";
			case 5 -> "coin_diamond";
			default -> "coin_emerald";
		});
	}

	// Pilih indeks spesies tertimbang spawn_weight dari FishConfig.
	private static int rollFishIdx(final java.util.Random random) {
		double total = 0.0;
		for (FishConfig.SpeciesDef def : FishConfig.all()) {
			total += Math.max(0.0, def.spawnWeight());
		}
		if (!(total > 0)) {
			return 0;
		}
		double roll = random.nextDouble() * total;
		for (int i = 0; i < FishConfig.all().size(); i++) {
			roll -= Math.max(0.0, FishConfig.all().get(i).spawnWeight());
			if (roll < 0) {
				return i;
			}
		}
		return FishConfig.all().size() - 1;
	}

	public static void interact(final ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel serverLevel)) {
			return;
		}
		UUID uuid = player.getUUID();
		FishingCollectionState state = FishingCollectionState.obtain(serverLevel);
		int fishIdx = state.questFishIdx(uuid);
		if (fishIdx < 0) {
			fishIdx = rollFishIdx(new java.util.Random(serverLevel.getRandom().nextLong()));
			int needed = neededFor(fishIdx);
			int rewardCount = rewardCountFor(fishIdx);
			state.assignQuest(uuid, fishIdx, needed, fishIdx, rewardCount);
			player.sendSystemMessage(Component.translatable("message.fishing_life.quest.new",
					fishName(fishIdx), needed,
					rewardCount, coinName(fishIdx)).withStyle(ChatFormatting.YELLOW));
			return;
		}
		int progress = state.questProgress(uuid);
		int needed = state.questNeeded(uuid);
		if (progress < needed) {
			player.sendSystemMessage(Component.translatable("message.fishing_life.quest.progress",
					fishName(fishIdx), progress, needed).withStyle(ChatFormatting.GRAY));
			return;
		}
		int rewardCount = state.questRewardCount(uuid);
		ItemStack reward = new ItemStack(rewardCoin(fishIdx), rewardCount);
		if (!player.getInventory().add(reward)) {
			player.drop(reward, false);
		}
		state.clearQuest(uuid);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
		player.sendSystemMessage(Component.translatable("message.fishing_life.quest.done",
				fishName(fishIdx), rewardCount, coinName(fishIdx)).withStyle(ChatFormatting.GREEN));
	}
}
