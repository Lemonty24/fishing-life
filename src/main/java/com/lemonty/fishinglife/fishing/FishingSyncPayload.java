package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Server -> client untuk HUD minigame. Field lama (progress..active) tetap di
// depan demi kompatibilitas; field baru untuk fase Fishing Planet di belakang:
// state (0 waiting,1 hookset,2 fight,3 landing), stamina/distance/drag/timer 0..1,
// bobberState (0 idle,1 nibble,2 bite). Ditambah di belakang (kompat):
// fishState (0 calm,1 run,2 jump), speciesIdx ke FishConfig.all() (-1 belum
// diketahui), tier, berat kg & panjang cm ikan yang sedang dilawan.
public record FishingSyncPayload(float progress, float tension, float timing, float timingZoneMin,
		float timingZoneMax, boolean active, int state, float stamina01, float distance01, float drag01,
		float timer01, int bobberState, int fishState, int speciesIdx, int fishTier, float fishWeightKg,
		int fishLengthCm) implements CustomPacketPayload {
	public static final Type<FishingSyncPayload> TYPE = new Type<>(FishingLife.id("fishing_sync"));
	public static final StreamCodec<FriendlyByteBuf, FishingSyncPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeFloat(payload.progress());
				buf.writeFloat(payload.tension());
				buf.writeFloat(payload.timing());
				buf.writeFloat(payload.timingZoneMin());
				buf.writeFloat(payload.timingZoneMax());
				buf.writeBoolean(payload.active());
				buf.writeInt(payload.state());
				buf.writeFloat(payload.stamina01());
				buf.writeFloat(payload.distance01());
				buf.writeFloat(payload.drag01());
				buf.writeFloat(payload.timer01());
				buf.writeInt(payload.bobberState());
				buf.writeInt(payload.fishState());
				buf.writeInt(payload.speciesIdx());
				buf.writeInt(payload.fishTier());
				buf.writeFloat(payload.fishWeightKg());
				buf.writeInt(payload.fishLengthCm());
			},
			buf -> new FishingSyncPayload(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
					buf.readFloat(), buf.readBoolean(), buf.readInt(), buf.readFloat(), buf.readFloat(),
					buf.readFloat(), buf.readFloat(), buf.readInt(), buf.readInt(), buf.readInt(),
					buf.readInt(), buf.readFloat(), buf.readInt()));

	public FishingSyncPayload(final float progress, final float tension, final float timing,
			final float timingZoneMin, final float timingZoneMax, final boolean active) {
		this(progress, tension, timing, timingZoneMin, timingZoneMax, active, 0, 0.0f, 1.0f, 0.5f, 0.0f, 0,
				0, -1, 0, 0.0f, 0);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
