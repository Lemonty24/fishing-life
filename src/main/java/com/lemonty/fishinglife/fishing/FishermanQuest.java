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
// FishingCollectionState); hadiah koin sesuai kelangkaan ikan.
public final class FishermanQuest {
	public static final String[] FISH_NAMES = {"sardine", "bass", "catfish", "snapper", "tuna", "eel"};
	// Kebutuhan tangkapan per indeks ikan (sarden mudah, sidat sulit).
	private static final int[] NEEDED = {8, 6, 5, 4, 3, 2};
	// Bobot acak pemilihan quest (ikan umum lebih sering muncul).
	private static final int[] WEIGHTS = {30, 22, 18, 12, 10, 8};
	// Hadiah: jenis koin per indeks + jumlahnya.
	private static final int[] REWARD_COUNT = {2, 3, 1, 2, 3, 1};

	private FishermanQuest() {
	}

	public static Component fishName(final int fishIdx) {
		return Component.translatable("item.fishing_life.raw_" + FISH_NAMES[fishIdx]);
	}

	public static Item rewardCoin(final int fishIdx) {
		return switch (fishIdx) {
			case 0, 1 -> ModItems.COIN_SILVER;
			case 2, 3, 4 -> ModItems.COIN_GOLD;
			default -> ModItems.COIN_DIAMOND;
		};
	}

	public static Component coinName(final int fishIdx) {
		return Component.translatable("item.fishing_life." + switch (fishIdx) {
			case 0, 1 -> "coin_silver";
			case 2, 3, 4 -> "coin_gold";
			default -> "coin_diamond";
		});
	}

	private static int rollFishIdx(final java.util.Random random) {
		int total = 0;
		for (int w : WEIGHTS) {
			total += w;
		}
		int roll = random.nextInt(total);
		for (int i = 0; i < WEIGHTS.length; i++) {
			roll -= WEIGHTS[i];
			if (roll < 0) {
				return i;
			}
		}
		return 0;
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
			state.assignQuest(uuid, fishIdx, NEEDED[fishIdx], fishIdx, REWARD_COUNT[fishIdx]);
			player.sendSystemMessage(Component.translatable("message.fishing_life.quest.new",
					fishName(fishIdx), NEEDED[fishIdx],
					REWARD_COUNT[fishIdx], coinName(fishIdx)).withStyle(ChatFormatting.YELLOW));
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
