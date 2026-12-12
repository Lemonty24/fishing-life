package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Client -> server tiap tick selama sesi minigame aktif: status reel (tahan klik),
// posisi drag (0..1 dari mouse wheel), dan tombol landing (edge sekali kirim).
public record FishingReelPayload(boolean reeling, float drag, boolean landingPressed) implements CustomPacketPayload {
	public static final Type<FishingReelPayload> TYPE = new Type<>(FishingLife.id("fishing_reel"));
	public static final StreamCodec<FriendlyByteBuf, FishingReelPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeBoolean(payload.reeling());
				buf.writeFloat(payload.drag());
				buf.writeBoolean(payload.landingPressed());
			},
			buf -> new FishingReelPayload(buf.readBoolean(), buf.readFloat(), buf.readBoolean()));

	public FishingReelPayload(final boolean reeling) {
		this(reeling, 0.5f, false);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
