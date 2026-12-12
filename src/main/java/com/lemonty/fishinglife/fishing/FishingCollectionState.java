package com.lemonty.fishinglife.fishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.lemonty.fishinglife.FishingLife;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Data koleksi & quest per pemain (tersimpan di level): jumlah tangkapan
// per spesies, rekor berat (gram) + panjang ikan terberat (cm), total,
// jumlah shiny, dan quest Fisherman aktif.
// Kunci datar "<uuid>:<jenis>:<speciesId>" supaya codec sederhana.
// v2 (migrasi daftar ikan baru): kunci lama berbasis indeks numerik
// (":c:12" dsb.) dipertahankan apa adanya di map (tidak crash, tidak
// ditampilkan lagi); marker "v2" mencegah migrasi berulang.
public class FishingCollectionState extends SavedData {
	public static final Codec<FishingCollectionState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("entries", new HashMap<>())
			.forGetter(FishingCollectionState::getEntries)
	).apply(instance, entries -> new FishingCollectionState(entries)));

	public static final SavedDataType<FishingCollectionState> TYPE = new SavedDataType<>(
			FishingLife.id("collection"), () -> new FishingCollectionState(new HashMap<>()),
			CODEC, DataFixTypes.LEVEL);

	private final Map<String, Integer> entries;

	public FishingCollectionState(final Map<String, Integer> entries) {
		this.entries = entries == null ? new HashMap<>() : new HashMap<>(entries);
		migrateV2();
	}

	public Map<String, Integer> getEntries() {
		return this.entries;
	}

	// Migrasi save lama -> format v2 berbasis speciesId. Sekali jalan:
	// - hitung kunci lama ":c:<angka>"/":b:<angka>"/":y:<angka>" (dilewati,
	//   nilainya tidak diubah supaya save lama tetap terbaca aman),
	// - quest lama yang menunjuk indeks daftar lama dibersihkan,
	// - pasang marker "v2".
	private void migrateV2() {
		if (entries.containsKey("v2")) {
			return;
		}
		int skipped = 0;
		int questsCleared = 0;
		for (Map.Entry<String, Integer> entry : entries.entrySet()) {
			String key = entry.getKey();
			if (key.matches(".*:(c|b|y):\\d+") && !key.matches(".*:(c|b|y):\\d+:\\d+")) {
				// Kunci lama memakai indeks ikan numerik di ujung.
				skipped++;
			}
			if (key.endsWith(":quest") && entry.getValue() != null && entry.getValue() >= 0) {
				entry.setValue(-1);
				questsCleared++;
			}
		}
		entries.put("v2", 1);
		FishingLife.LOGGER.info("Fishing Life: migrasi koleksi v2 — {} entri ikan lama (indeks numerik) dilewati, {} quest lama dibersihkan",
				skipped, questsCleared);
		this.setDirty();
	}

	public static FishingCollectionState obtain(final ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	private int get(final UUID uuid, final String kind, final String speciesId) {
		return this.entries.getOrDefault(uuid + ":" + kind + ":" + speciesId, 0);
	}

	private void set(final UUID uuid, final String kind, final String speciesId, final int value) {
		this.entries.put(uuid + ":" + kind + ":" + speciesId, value);
		this.setDirty();
	}

	// --- API berbasis speciesId(String) ---

	public int count(final UUID uuid, final String speciesId) {
		return speciesId == null ? 0 : get(uuid, "c", speciesId);
	}

	// Rekor berat terberat (gram) untuk spesies.
	public int bestWeightG(final UUID uuid, final String speciesId) {
		return speciesId == null ? 0 : get(uuid, "w", speciesId);
	}

	// Panjang (cm) dari ikan terberat yang tercatat untuk spesies.
	public int bestLengthCm(final UUID uuid, final String speciesId) {
		return speciesId == null ? 0 : get(uuid, "bl", speciesId);
	}

	// Jumlah varian shiny per spesies.
	public int shiny(final UUID uuid, final String speciesId) {
		return speciesId == null ? 0 : get(uuid, "y", speciesId);
	}

	public int total(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":t:0", 0);
	}

	// Ikan legendaris (tier 6): jumlah tertangkap & rekor panjang (cm).
	public int legendaryCount(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":L:0", 0);
	}

	public int legendaryBest(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":lb:0", 0);
	}

	// Dicatat dari loop tangkapan utama (tier 6): hanya L/lb, TANPA total++
	// karena recordCatch sudah menaikkan total untuk ikan yang sama.
	public void recordLegendary(final UUID uuid, final int lengthCm) {
		this.entries.put(uuid + ":L:0", legendaryCount(uuid) + 1);
		if (lengthCm > legendaryBest(uuid)) {
			this.entries.put(uuid + ":lb:0", lengthCm);
		}
		this.setDirty();
	}

	public void recordCatch(final UUID uuid, final String speciesId, final double weightKg,
			final int lengthCm, final int amount, final boolean shiny) {
		if (speciesId == null || FishConfig.byId(speciesId) == null) {
			FishingLife.LOGGER.warn("Fishing Life: recordCatch untuk speciesId tak dikenal '{}', dilewati", speciesId);
			return;
		}
		int weightG = (int) Math.round(Math.max(0.0, weightKg) * 1000.0);
		for (int i = 0; i < amount; i++) {
			set(uuid, "c", speciesId, count(uuid, speciesId) + 1);
			// Rekor berbasis BERAT (bukan panjang semata): hanya ikan yang
			// lebih berat yang mengganti rekor + panjang tercatatnya.
			if (weightG > bestWeightG(uuid, speciesId)) {
				set(uuid, "w", speciesId, weightG);
				set(uuid, "bl", speciesId, lengthCm);
			}
			if (shiny) {
				set(uuid, "y", speciesId, shiny(uuid, speciesId) + 1);
			}
			this.entries.put(uuid + ":t:0", total(uuid) + 1);
			this.setDirty();
		}
	}

	// --- Overload berbasis indeks registry (delegasi via FishConfig.idAt) ---
	// Dipakai kode lama (jurnal/quest) yang masih bekerja dengan indeks.

	public int count(final UUID uuid, final int fishIdx) {
		return count(uuid, FishConfig.idAt(fishIdx));
	}

	public int bestWeightG(final UUID uuid, final int fishIdx) {
		return bestWeightG(uuid, FishConfig.idAt(fishIdx));
	}

	public int bestLengthCm(final UUID uuid, final int fishIdx) {
		return bestLengthCm(uuid, FishConfig.idAt(fishIdx));
	}

	public int shiny(final UUID uuid, final int fishIdx) {
		return shiny(uuid, FishConfig.idAt(fishIdx));
	}

	// --- Quest Fisherman ---
	// Nilai quest disimpan sebagai INDEKS registry baru (0..22); data lama
	// sudah dibersihkan migrasi v2.

	public int questFishIdx(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":quest", -1);
	}

	public int questBaseline(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":qbase:0", 0);
	}

	public int questNeeded(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":qneed:0", 0);
	}

	public int questRewardCoin(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":qcoin:0", 0);
	}

	public int questRewardCount(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":qcount:0", 0);
	}

	public int questProgress(final UUID uuid) {
		int idx = questFishIdx(uuid);
		if (idx < 0) {
			return 0;
		}
		String speciesId = FishConfig.idAt(idx);
		if (speciesId == null) {
			FishingLife.LOGGER.warn("Fishing Life: questFishIdx {} di luar registry, quest dibersihkan", idx);
			clearQuest(uuid);
			return 0;
		}
		return Math.max(0, count(uuid, speciesId) - questBaseline(uuid));
	}

	public void assignQuest(final UUID uuid, final int fishIdx, final int needed,
			final int rewardCoin, final int rewardCount) {
		String speciesId = FishConfig.idAt(fishIdx);
		if (speciesId == null) {
			FishingLife.LOGGER.warn("Fishing Life: assignQuest indeks {} di luar registry, dilewati", fishIdx);
			return;
		}
		this.entries.put(uuid + ":quest", fishIdx);
		this.entries.put(uuid + ":qbase:0", count(uuid, speciesId));
		this.entries.put(uuid + ":qneed:0", needed);
		this.entries.put(uuid + ":qcoin:0", rewardCoin);
		this.entries.put(uuid + ":qcount:0", rewardCount);
		this.setDirty();
	}

	public void clearQuest(final UUID uuid) {
		this.entries.put(uuid + ":quest", -1);
		this.entries.put(uuid + ":qbase:0", 0);
		this.entries.put(uuid + ":qneed:0", 0);
		this.entries.put(uuid + ":qcoin:0", 0);
		this.entries.put(uuid + ":qcount:0", 0);
		this.setDirty();
	}
}
