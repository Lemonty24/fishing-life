package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Data turnamen mancing v0.4: status aktif, tick selesai (gameTime), dan
// poin per pemain. Kunci datar "t:active", "t:end", "<uuid>:pts".
public class FishingTournamentState extends SavedData {
	public static final Codec<FishingTournamentState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("entries", new HashMap<>())
			.forGetter(FishingTournamentState::getEntries)
	).apply(instance, entries -> new FishingTournamentState(entries)));

	public static final SavedDataType<FishingTournamentState> TYPE = new SavedDataType<>(
			FishingLife.id("tournament"), () -> new FishingTournamentState(new HashMap<>()),
			CODEC, DataFixTypes.LEVEL);

	private final Map<String, Integer> entries;

	public FishingTournamentState(final Map<String, Integer> entries) {
		this.entries = entries == null ? new HashMap<>() : new HashMap<>(entries);
	}

	public Map<String, Integer> getEntries() {
		return this.entries;
	}

	public static FishingTournamentState obtain(final ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean active() {
		return this.entries.getOrDefault("t:active", 0) != 0;
	}

	public int endTick() {
		return this.entries.getOrDefault("t:end", 0);
	}

	public int points(final UUID uuid) {
		return this.entries.getOrDefault(uuid + ":pts", 0);
	}

	public void start(final int endTick) {
		this.entries.put("t:active", 1);
		this.entries.put("t:end", endTick);
		this.entries.keySet().removeIf(key -> key.endsWith(":pts"));
		this.setDirty();
	}

	public void addPoints(final UUID uuid, final int pts) {
		this.entries.merge(uuid + ":pts", pts, Integer::sum);
		this.setDirty();
	}

	// Klasemen menurun: pasangan (uuid, poin) hanya untuk pemain berpoin > 0.
	public List<Map.Entry<UUID, Integer>> standings() {
		List<Map.Entry<UUID, Integer>> list = new ArrayList<>();
		for (Map.Entry<String, Integer> entry : this.entries.entrySet()) {
			if (entry.getKey().endsWith(":pts") && entry.getValue() > 0) {
				try {
					list.add(Map.entry(UUID.fromString(
							entry.getKey().substring(0, entry.getKey().length() - 4)), entry.getValue()));
				} catch (IllegalArgumentException ignored) {
					// Kunci bukan milik pemain, abaikan.
				}
			}
		}
		list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
		return list;
	}

	// Selesai: nonaktifkan & bersihkan poin untuk turnamen berikutnya.
	public void clear() {
		this.entries.put("t:active", 0);
		this.entries.put("t:end", 0);
		this.entries.keySet().removeIf(key -> key.endsWith(":pts"));
		this.setDirty();
	}
}
