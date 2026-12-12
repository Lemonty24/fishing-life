package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import com.lemonty.fishinglife.entity.FishermanEntity;
import com.lemonty.fishinglife.entity.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.UUID;

// Jadwal Fisherman: SATU per dunia, muncul SIANG hari di permukaan village
// terdekat dari player (diutamakan dekat air). Persisten; mati = boleh spawn lagi
// pada pemeriksaan berikutnya (siang).
public final class FishermanManager {
	private static final int CHECK_INTERVAL = 200;
	private static final int VILLAGE_RADIUS = 96;
	private static final int WATER_SCAN_RADIUS = 16;

	private FishermanManager() {
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(FishermanManager::tick);
	}

	private static void tick(final ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD || level.getGameTime() % CHECK_INTERVAL != 0L) {
			return;
		}
		final FishermanState state = level.getDataStorage().computeIfAbsent(FishermanState.TYPE);
		final long timeOfDay = level.getOverworldClockTime() % 24000L;
		final boolean night = timeOfDay >= 13000L && timeOfDay < 23000L;
		if (night) {
			return;
		}
		FishermanEntity existing = resolve(level, state);
		if (existing == null && !state.getUuid().isBlank()) {
			existing = recover(level, state);
			if (existing == null) {
				// Terkonfirmasi mati/despawn permanen: izinkan spawn baru.
				state.setUuid("");
			}
		}
		if (existing != null) {
			return;
		}
		spawnAtVillageWater(level, state);
	}

	private static FishermanEntity resolve(final ServerLevel level, final FishermanState state) {
		final String uuidText = state.getUuid();
		if (uuidText == null || uuidText.isBlank()) {
			return null;
		}
		try {
			final var entity = level.getEntity(UUID.fromString(uuidText));
			return entity instanceof FishermanEntity fisherman && fisherman.isAlive() ? fisherman : null;
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static FishermanEntity recover(final ServerLevel level, final FishermanState state) {
		if (state.getHomeX() == Long.MIN_VALUE || state.getHomeZ() == Long.MIN_VALUE) {
			return null;
		}
		level.getChunk((int) state.getHomeX() >> 4, (int) state.getHomeZ() >> 4);
		return resolve(level, state);
	}

	private static BlockPos surface(final ServerLevel level, final BlockPos pos) {
		final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
		return new BlockPos(pos.getX(), y, pos.getZ());
	}

	// Cari permukaan dekat village yang bersebelahan air (tepi danau/sungai);
	// fallback ke permukaan village itu sendiri bila tidak ada air.
	private static BlockPos villageWaterSurface(final ServerLevel level, final BlockPos near) {
		final BlockPos village = level.findNearestMapStructure(StructureTags.VILLAGE, near, VILLAGE_RADIUS, false);
		if (village == null) {
			return null;
		}
		for (int radius = 0; radius <= WATER_SCAN_RADIUS; radius += 2) {
			for (int dx = -radius; dx <= radius; dx += 2) {
				for (int dz = -radius; dz <= radius; dz += 2) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
						continue;
					}
					final BlockPos pos = surface(level, village.offset(dx, 0, dz));
					if (hasAdjacentWater(level, pos) || level.getBlockState(pos.below()).is(Blocks.WATER)) {
						return pos;
					}
				}
			}
		}
		return surface(level, village);
	}

	private static boolean hasAdjacentWater(final ServerLevel level, final BlockPos pos) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (level.getBlockState(pos.offset(dx, 0, dz)).is(Blocks.WATER)
						|| level.getBlockState(pos.offset(dx, -1, dz)).is(Blocks.WATER)) {
					return true;
				}
			}
		}
		return false;
	}

	private static void spawnAtVillageWater(final ServerLevel level, final FishermanState state) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}
			final BlockPos pos = villageWaterSurface(level, player.blockPosition());
			if (pos == null) {
				continue;
			}
			final FishermanEntity fisherman = new FishermanEntity(ModEntities.FISHERMAN, level);
			fisherman.snapTo(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, player.getYRot(), 0.0F);
			fisherman.setPersistenceRequired();
			fisherman.setItemSlot(EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(Items.FISHING_ROD));
			fisherman.refreshTrades();
			if (level.addFreshEntity(fisherman)) {
				state.setUuid(fisherman.getUUID().toString());
				state.setHome(pos.getX(), pos.getY(), pos.getZ());
				FishingLife.LOGGER.info("Fisherman muncul di village dekat {} pada ({}, {}, {})",
						player.getName().getString(), pos.getX(), pos.getY(), pos.getZ());
				return;
			}
		}
	}
}
