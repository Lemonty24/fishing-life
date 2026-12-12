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
// per ikan, ukuran terbesar (cm), total, dan quest Fisherman aktif.
// Kunci datar "<uuid>:<jenis>:<indeksIkan>" supaya codec sederhana.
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
	}

	public Map<String, Integer> getEntries() {
		return this.entries;
	}

	public static FishingCollectionState obtain(final ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	private int get(final UUID uuid, final String kind, final int idx) {
		return this.entries.getOrDefault(uuid + ":" + kind + ":" + idx, 0);
	}

	private void set(final UUID uuid, final String kind, final int idx, final int value) {
		this.entries.put(uuid + ":" + kind + ":" + idx, value);
		this.setDirty();
	}

	public int count(final UUID uuid, final int fishIdx) {
		return get(uuid, "c", fishIdx);
	}

	public int best(final UUID uuid, final int fishIdx) {
		return get(uuid, "b", fishIdx);
	}

	// Jumlah varian shiny (langka, ukuran ×≥1.5) per ikan — v0.3.
	public int shiny(final UUID uuid, final int fishIdx) {
		return get(uuid, "y", fishIdx);
	}

	public int total(final UUID uuid) {
		return get(uuid, "t", 0);
	}

	// Ikan legendaris bos v0.4: jumlah tertangkap & rekor ukuran (cm).
	public int legendaryCount(final UUID uuid) {
		return get(uuid, "L", 0);
	}

	public int legendaryBest(final UUID uuid) {
		return get(uuid, "lb", 0);
	}

	public void recordLegendary(final UUID uuid, final int sizeCm) {
		set(uuid, "L", 0, legendaryCount(uuid) + 1);
		if (sizeCm > legendaryBest(uuid)) {
			set(uuid, "lb", 0, sizeCm);
		}
		set(uuid, "t", 0, total(uuid) + 1);
	}

	public void recordCatch(final UUID uuid, final int fishIdx, final int sizeCm, final int amount) {
		recordCatch(uuid, fishIdx, sizeCm, amount, false);
	}

	public void recordCatch(final UUID uuid, final int fishIdx, final int sizeCm, final int amount,
			final boolean shiny) {
		for (int i = 0; i < amount; i++) {
			set(uuid, "c", fishIdx, count(uuid, fishIdx) + 1);
			if (sizeCm > best(uuid, fishIdx)) {
				set(uuid, "b", fishIdx, sizeCm);
			}
			if (shiny) {
				set(uuid, "y", fishIdx, shiny(uuid, fishIdx) + 1);
			}
			set(uuid, "t", 0, total(uuid) + 1);
		}
	}

	// --- Quest Fisherman ---
	public int questFishIdx(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":quest", -1);
	}

	public int questBaseline(final UUID uuid) {
		return get(uuid, "qbase", 0);
	}

	public int questNeeded(final UUID uuid) {
		return get(uuid, "qneed", 0);
	}

	public int questRewardCoin(final UUID uuid) {
		return get(uuid, "qcoin", 0);
	}

	public int questRewardCount(final UUID uuid) {
		return get(uuid, "qcount", 0);
	}

	public int questProgress(final UUID uuid) {
		int idx = questFishIdx(uuid);
		if (idx < 0) {
			return 0;
		}
		return Math.max(0, count(uuid, idx) - questBaseline(uuid));
	}

	public void assignQuest(final UUID uuid, final int fishIdx, final int needed,
			final int rewardCoin, final int rewardCount) {
		this.entries.put(uuid + ":quest", fishIdx);
		set(uuid, "qbase", 0, count(uuid, fishIdx));
		set(uuid, "qneed", 0, needed);
		set(uuid, "qcoin", 0, rewardCoin);
		set(uuid, "qcount", 0, rewardCount);
		this.setDirty();
	}

	public void clearQuest(final UUID uuid) {
		this.entries.put(uuid + ":quest", -1);
		set(uuid, "qbase", 0, 0);
		set(uuid, "qneed", 0, 0);
		set(uuid, "qcoin", 0, 0);
		set(uuid, "qcount", 0, 0);
		this.setDirty();
	}
}
