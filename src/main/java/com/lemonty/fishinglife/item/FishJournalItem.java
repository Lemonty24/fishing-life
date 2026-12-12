package com.lemonty.fishinglife.item;

import com.lemonty.fishinglife.fishing.FishingCollectionState;
import com.lemonty.fishinglife.fishing.FishingJournalPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

// Jurnal Koleksi: klik kanan untuk membuka layar jurnal (jumlah tangkapan
// & rekor ukuran per ikan + quest Fisherman aktif). Data dari server.
public class FishJournalItem extends Item {
	public FishJournalItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			UUID uuid = player.getUUID();
			FishingCollectionState state = FishingCollectionState.obtain(serverLevel);
			int species = ModItems.FISH_RAW.size();
			int[] counts = new int[species];
			int[] bestWeightsG = new int[species];
			int[] bestLengths = new int[species];
			int[] shinies = new int[species];
			for (int i = 0; i < species; i++) {
				counts[i] = state.count(uuid, i);
				bestWeightsG[i] = state.bestWeightG(uuid, i);
				bestLengths[i] = state.bestLengthCm(uuid, i);
				shinies[i] = state.shiny(uuid, i);
			}
			ServerPlayNetworking.send(serverPlayer, new FishingJournalPayload(counts, bestWeightsG, bestLengths, shinies,
					state.total(uuid), state.questFishIdx(uuid),
					state.questProgress(uuid), state.questNeeded(uuid),
					state.legendaryCount(uuid), state.legendaryBest(uuid)));
		}
		return InteractionResult.SUCCESS;
	}
}
