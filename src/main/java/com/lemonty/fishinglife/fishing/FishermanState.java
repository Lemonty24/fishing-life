package com.lemonty.fishinglife.fishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.lemonty.fishinglife.FishingLife;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

// Satu Fisherman per dunia : UUID + home
// terakhir. Kosong = belum spawn / sudah mati (boleh spawn siang berikutnya).
public class FishermanState extends SavedData {
	public static final Codec<FishermanState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.STRING.optionalFieldOf("fishermanUuid", "").forGetter(FishermanState::getUuid),
		Codec.LONG.optionalFieldOf("homeX", Long.MIN_VALUE).forGetter(FishermanState::getHomeX),
		Codec.LONG.optionalFieldOf("homeY", Long.MIN_VALUE).forGetter(FishermanState::getHomeY),
		Codec.LONG.optionalFieldOf("homeZ", Long.MIN_VALUE).forGetter(FishermanState::getHomeZ)
	).apply(instance, FishermanState::new));

	public static final SavedDataType<FishermanState> TYPE = new SavedDataType<>(
		FishingLife.id("fisherman"), FishermanState::new, CODEC, DataFixTypes.LEVEL);

	private String uuid;
	private long homeX;
	private long homeY;
	private long homeZ;

	public FishermanState() {
		this("", Long.MIN_VALUE, Long.MIN_VALUE, Long.MIN_VALUE);
	}

	public FishermanState(final String uuid, final long homeX, final long homeY, final long homeZ) {
		this.uuid = uuid;
		this.homeX = homeX;
		this.homeY = homeY;
		this.homeZ = homeZ;
	}

	public String getUuid() {
		return this.uuid;
	}

	public void setUuid(final String uuid) {
		this.uuid = uuid == null ? "" : uuid;
		this.setDirty();
	}

	public long getHomeX() {
		return this.homeX;
	}

	public long getHomeY() {
		return this.homeY;
	}

	public long getHomeZ() {
		return this.homeZ;
	}

	public void setHome(final long x, final long y, final long z) {
		this.homeX = x;
		this.homeY = y;
		this.homeZ = z;
		this.setDirty();
	}
}
