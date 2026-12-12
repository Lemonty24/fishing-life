package com.lemonty.fishinglife.fishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.lemonty.fishinglife.FishingLife;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

// Total plastic_scrap yang pernah didaur ulang per player (milestone pesan).
public class RecycleState extends SavedData {
	public static final Codec<RecycleState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("recycled").forGetter(state -> state.counts)
	).apply(instance, RecycleState::new));

	public static final SavedDataType<RecycleState> TYPE = new SavedDataType<>(
		FishingLife.id("recycle"), RecycleState::new, CODEC, DataFixTypes.LEVEL);

	private final Map<String, Integer> counts = new HashMap<>();

	public RecycleState() {
	}

	public RecycleState(final Map<String, Integer> counts) {
		this.counts.putAll(counts);
	}

	public int countOf(final String uuid) {
		return this.counts.getOrDefault(uuid, 0);
	}

	public void add(final String uuid, final int amount) {
		this.counts.merge(uuid, amount, Integer::sum);
		this.setDirty();
	}
}
