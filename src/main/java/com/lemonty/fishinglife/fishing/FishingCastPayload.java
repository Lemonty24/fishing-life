package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Client -> server sekali saat lemparan terisi dilepas: power 0..1 dan posisi
// kursor akurasi 0..1 (0.5 = tengah/sempurna).
public record FishingCastPayload(float power, float accuracy) implements CustomPacketPayload {
	public static final Type<FishingCastPayload> TYPE = new Type<>(FishingLife.id("fishing_cast"));
	public static final StreamCodec<FriendlyByteBuf, FishingCastPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeFloat(payload.power());
				buf.writeFloat(payload.accuracy());
			},
			buf -> new FishingCastPayload(buf.readFloat(), buf.readFloat()));

	public FishingCastPayload(final float power) {
		this(power, 0.5f);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
