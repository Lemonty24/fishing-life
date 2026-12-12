package com.lemonty.fishinglife.fishing;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import java.util.Set;

// Spot memancing v0.3: tipe spot dari bioma posisi kail + skor kualitas
// (kedalaman air, luas perairan, tanaman air/karang, langit terbuka, hujan).
// Skor menentukan tier POOR/GOOD/GREAT yang memengaruhi kesulitan minigame,
// lebar zona timing, peluang ikan bioma, ukuran tangkapan, dan varian shiny.
public final class FishingSpot {
	// Tipe spot berdasarkan nama bioma (path registry) di posisi kail.
	public enum Type {
		LAKE("spot.fishing_life.type.lake"),
		RIVER("spot.fishing_life.type.river"),
		OCEAN("spot.fishing_life.type.ocean"),
		WARM_SEA("spot.fishing_life.type.warm_sea"),
		SWAMP("spot.fishing_life.type.swamp"),
		FROZEN("spot.fishing_life.type.frozen"),
		// Laut dalam v0.4: hanya dari perahu di perairan laut (bukan hangat beku).
		DEEP_SEA("spot.fishing_life.type.deep_sea");

		final String langKey;

		Type(final String langKey) {
			this.langKey = langKey;
		}

		String langKey() {
			return this.langKey;
		}
	}

	// Tier kualitas spot dari skor 0+.
	public enum Quality {
		POOR("spot.fishing_life.quality.poor"),
		GOOD("spot.fishing_life.quality.good"),
		GREAT("spot.fishing_life.quality.great");

		final String langKey;

		Quality(final String langKey) {
			this.langKey = langKey;
		}

		String langKey() {
			return this.langKey;
		}
	}

	public record Spot(Type type, Quality quality, int score) {
	}

	private FishingSpot() {
	}

	// Deteksi spot pada posisi kail: tipe dari bioma, skor dari lingkungan air.
	public static Spot detect(final ServerLevel level, final BlockPos hookPos) {
		return detect(level, hookPos, false);
	}

	// Deteksi dengan konteks kendaraan: dari perahu di laut terbuka menjadi
	// spot DEEP_SEA (v0.4) dengan skor dasar tertinggi.
	public static Spot detect(final ServerLevel level, final BlockPos hookPos, final boolean inBoat) {
		String path = level.getBiomeManager().getBiome(hookPos).unwrapKey()
				.map(key -> key.identifier().getPath()).orElse("");
		Type type = typeFromBiome(path);
		if (inBoat && (type == Type.OCEAN || type == Type.WARM_SEA)) {
			type = Type.DEEP_SEA;
		}

		int score = baseScore(type);
		// Kedalaman: blok air di bawah kail (maks 6) ×4.
		int depth = 0;
		for (int i = 1; i <= 6; i++) {
			if (level.getFluidState(hookPos.below(i)).getType() == Fluids.WATER) {
				depth++;
			} else {
				break;
			}
		}
		score += depth * 4;
		// Luas perairan: permukaan air di sekitar (radius 2, y sama) maks +20.
		int waterAround = 0;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				BlockPos p = hookPos.offset(dx, 0, dz);
				if (level.getFluidState(p).getType() == Fluids.WATER) {
					waterAround++;
				}
			}
		}
		score += Math.min(20, waterAround);
		// Tanaman/karang air di sekitar menandakan ekosistem hidup (+10).
		if (hasAquaticPlants(level, hookPos)) {
			score += 10;
		}
		// Langit terbuka & hujan sedikit menaikkan kualitas.
		if (level.canSeeSky(hookPos)) {
			score += 5;
		}
		if (level.isRainingAt(hookPos)) {
			score += 5;
		}

		Quality quality = score >= 55 ? Quality.GREAT : score >= 35 ? Quality.GOOD : Quality.POOR;
		return new Spot(type, quality, score);
	}

	// Skor dasar per tipe: laut hangat & laut paling subur, danau biasa.
	private static int baseScore(final Type type) {
		return switch (type) {
			case DEEP_SEA -> 25;
			case OCEAN -> 20;
			case WARM_SEA -> 15;
			case RIVER, SWAMP -> 10;
			case FROZEN -> 5;
			case LAKE -> 0;
		};
	}

	// Pemetaan nama bioma vanilla ke tipe spot (urutan penting: beku & hangat
	// dicek sebelum laut/sungai umum).
	private static Type typeFromBiome(final String path) {
		if (path.contains("warm_ocean") || path.contains("lukewarm_ocean")) {
			return Type.WARM_SEA;
		}
		if (path.contains("frozen") || path.contains("snowy")) {
			return Type.FROZEN;
		}
		if (path.contains("swamp") || path.contains("mangrove")) {
			return Type.SWAMP;
		}
		if (path.contains("river")) {
			return Type.RIVER;
		}
		if (path.contains("ocean") || path.contains("beach")) {
			return Type.OCEAN;
		}
		if (path.contains("jungle")) {
			return Type.SWAMP;
		}
		return Type.LAKE;
	}

	// Ada lamun/rumpai laut/karang dalam radius 2 (2 lapis vertikal)?
	private static boolean hasAquaticPlants(final ServerLevel level, final BlockPos center) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos p = center.offset(dx, dy, dz);
					if (level.getBlockState(p).is(Blocks.SEAGRASS)
							|| level.getBlockState(p).is(Blocks.KELP)
							|| level.getBlockState(p).is(Blocks.TUBE_CORAL)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	// Tag lokasi spesies (FishConfig.location) yang bisa muncul di tipe spot ini:
	// danau/kolam -> tier 1-2, sungai besar/pantai -> tier 3, laut dangkal -> tier 4,
	// laut dalam -> tier 5, samudra terbuka -> tier 6. Pemilihan spesies aktual
	// (termasuk syarat level joran) dilakukan FishConfig.pick di manager.
	public static Set<String> locationTags(final Type type) {
		return switch (type) {
			case LAKE, FROZEN -> Set.of(FishConfig.LOC_POND, FishConfig.LOC_LAKE_RIVER);
			case RIVER -> Set.of(FishConfig.LOC_LAKE_RIVER, FishConfig.LOC_BIG_RIVER_COAST);
			case SWAMP -> Set.of(FishConfig.LOC_POND);
			case OCEAN, WARM_SEA -> Set.of(FishConfig.LOC_BIG_RIVER_COAST, FishConfig.LOC_SHALLOW_SEA);
			case DEEP_SEA -> Set.of(FishConfig.LOC_DEEP_SEA, FishConfig.LOC_OPEN_OCEAN);
		};
	}

	// Aktivitas ikan 0..1 di spot ini (Chunk B rework): skor spot dasar,
	// puncak fajar/senja (sekitar tick 1000 & 12000), hujan, dan tier umpan.
	public static float activity(final Spot spot, final ServerLevel level, final BlockPos hookPos,
			final int baitTier) {
		float a = 0.25f + spot.score() / 120.0f;
		long tod = level.getOverworldClockTime() % 24000L;
		if (Math.abs(tod - 1000L) < 1500L || Math.abs(tod - 12000L) < 1500L) {
			a *= 1.3f;
		}
		if (level.isRainingAt(hookPos)) {
			a *= 1.25f;
		}
		a += baitTier * 0.05f;
		return Math.max(0.05f, Math.min(1.0f, a));
	}

	// Peluang ikan bioma ekstra per tier kualitas.
	public static float biomeChance(final Quality quality) {
		return switch (quality) {
			case GREAT -> 0.85f;
			case GOOD -> 0.65f;
			case POOR -> 0.40f;
		};
	}

	// Pengali ukuran tangkapan per tier kualitas.
	public static float sizeMult(final Quality quality) {
		return switch (quality) {
			case GREAT -> 1.35f;
			case GOOD -> 1.15f;
			case POOR -> 1.0f;
		};
	}

	// Peluang tambahan varian shiny per tier kualitas (basis 1.5% di manager).
	public static float shinyBonus(final Quality quality) {
		return switch (quality) {
			case GREAT -> 0.03f;
			case GOOD -> 0.01f;
			case POOR -> 0.0f;
		};
	}
}
