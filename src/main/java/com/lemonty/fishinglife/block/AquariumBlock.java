package com.lemonty.fishinglife.block;

import com.lemonty.fishinglife.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

// Akuarium pajangan (v0.4): blok tangki kaca; ikan mentah yang klik-kanan
// ke blok dilepas hidup di dalamnya (item entity display tanpa gravitasi,
// tidak bisa diambil/despawn, ditandai custom name tersembunyi), maks 3.
// Kosong tangan = ambil satu ikan kembali. Memecah blok menjatuhkan display
// sebagai item biasa (entity dilepas penandanya lewat onRemove tidak
// diperlukan: entity berada di dalam hitbox blok dan ikut terlihat).
public class AquariumBlock extends Block {
	public static final String MARKER = "fishing_life_aquarium";
	private static final int MAX_FISH = 3;

	public AquariumBlock(final BlockBehaviour.Properties properties) {
		super(properties);
	}

	private static List<ItemEntity> displayFish(final Level level, final BlockPos pos) {
		List<ItemEntity> result = new ArrayList<>();
		for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class,
				new AABB(pos).inflate(0.7D))) {
			if (entity.getCustomName() != null
					&& MARKER.equals(entity.getCustomName().getString())) {
				result.add(entity);
			}
		}
		return result;
	}

	private static boolean isDisplayFish(final ItemStack stack) {
		return ModItems.FISH_RAW.contains(stack.getItem())
				|| stack.is(ModItems.LEGENDARY_FISH);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack stack, final BlockState state,
			final Level level, final BlockPos pos, final Player player,
			final InteractionHand hand, final BlockHitResult hit) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		if (!isDisplayFish(stack)) {
			return InteractionResult.PASS;
		}
		List<ItemEntity> fish = displayFish(level, pos);
		if (fish.size() >= MAX_FISH) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.fishing_life.aquarium.full"));
			return InteractionResult.SUCCESS;
		}
		double[] offsets = {0.35D, 0.5D, 0.65D};
		double off = offsets[fish.size() % offsets.length];
		ItemStack one = new ItemStack(stack.getItem(), 1);
		ItemEntity entity = new ItemEntity(serverLevel,
				pos.getX() + off, pos.getY() + 0.5D, pos.getZ() + off, one);
		entity.setNoGravity(true);
		entity.setInvulnerable(true);
		entity.setNeverPickUp();
		entity.setUnlimitedLifetime();
		entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
		entity.setCustomName(Component.literal(MARKER));
		entity.setCustomNameVisible(false);
		serverLevel.addFreshEntity(entity);
		if (!serverPlayer.isCreative()) {
			stack.shrink(1);
		}
		serverLevel.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
				SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.7F, 1.1F);
		serverPlayer.sendOverlayMessage(Component.translatable("message.fishing_life.aquarium.added",
				one.getHoverName()));
		return InteractionResult.SUCCESS;
	}

	// Tangan kosong: ambil satu ikan pajangan kembali.
	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level,
			final BlockPos pos, final Player player, final BlockHitResult hitResult) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		List<ItemEntity> fish = displayFish(level, pos);
		if (fish.isEmpty()) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.fishing_life.aquarium.empty"));
			return InteractionResult.SUCCESS;
		}
		ItemEntity taken = fish.get(0);
		ItemStack stack = taken.getItem().copy();
		taken.discard();
		if (!serverPlayer.getInventory().add(stack)) {
			serverPlayer.drop(stack, false);
		}
		serverPlayer.sendOverlayMessage(Component.translatable("message.fishing_life.aquarium.taken",
				stack.getHoverName()));
		return InteractionResult.SUCCESS;
	}
}
