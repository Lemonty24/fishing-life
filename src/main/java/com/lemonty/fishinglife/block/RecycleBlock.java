package com.lemonty.fishinglife.block;

import com.lemonty.fishinglife.fishing.RecycleState;
import com.lemonty.fishinglife.item.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.item.ItemEntity;

// Blok daur ulang: klik kanan menukar 9 plastic_scrap -> 1 coin_copper.
// Milestone jumlah kumulatif diumumkan ke pemain (RecycleState).
public class RecycleBlock extends Block {
	private static final int SCRAP_PER_COIN = 9;
	private static final int[] MILESTONES = {9, 36, 90, 180, 360, 720, 1440};

	public RecycleBlock(final BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level,
			final BlockPos pos, final Player player, final BlockHitResult hitResult) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		final Item scrap = ModItems.PLASTIC_SCRAP;
		int available = 0;
		for (int i = 0; i < serverPlayer.getInventory().getContainerSize(); i++) {
			final ItemStack stack = serverPlayer.getInventory().getItem(i);
			if (stack.is(scrap)) {
				available += stack.getCount();
			}
		}
		final int batches = available / SCRAP_PER_COIN;
		if (batches <= 0) {
			serverPlayer.sendOverlayMessage(
					Component.translatable("message.fishing_life.recycle.none"));
			serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
					SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7F, 0.8F);
			return InteractionResult.SUCCESS;
		}
		// Konsumsi scrap dari slot pertama ke terakhir.
		int remaining = batches * SCRAP_PER_COIN;
		for (int i = 0; i < serverPlayer.getInventory().getContainerSize() && remaining > 0; i++) {
			final ItemStack stack = serverPlayer.getInventory().getItem(i);
			if (!stack.is(scrap)) {
				continue;
			}
			final int take = Math.min(stack.getCount(), remaining);
			stack.shrink(take);
			remaining -= take;
		}
		final ItemStack coins = new ItemStack(ModItems.COIN_COPPER, batches);
		if (!serverPlayer.getInventory().add(coins)) {
			final ItemEntity entity = new ItemEntity(serverLevel, pos.getX() + 0.5D, pos.getY() + 1.2D,
					pos.getZ() + 0.5D, coins);
			serverLevel.addFreshEntity(entity);
		}
		final RecycleState recycleState = serverLevel.getDataStorage().computeIfAbsent(RecycleState.TYPE);
		final String uuid = serverPlayer.getUUID().toString();
		final int before = recycleState.countOf(uuid);
		recycleState.add(uuid, batches * SCRAP_PER_COIN);
		final int after = recycleState.countOf(uuid);
		serverPlayer.sendOverlayMessage(
				Component.translatable("message.fishing_life.recycle.result", batches));
		for (int milestone : MILESTONES) {
			if (before < milestone && after >= milestone) {
				serverPlayer.sendSystemMessage(
						Component.translatable("message.fishing_life.recycle.milestone", after));
				break;
			}
		}
		serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
				SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.2F);
		return InteractionResult.SUCCESS;
	}
}
