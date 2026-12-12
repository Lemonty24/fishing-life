package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Dikirim client ke server tiap tick selama sesi minigame aktif: pemain
// sedang menahan klik kanan (reeling) atau tidak. Server tidak bisa
// mendeteksi klik tahan dari paket use vanilla, jadi client melaporkannya.
public record FishingReelPayload(boolean reeling) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FishingReelPayload> TYPE =
		new CustomPacketPayload.Type<>(FishingLife.id("fishing_reel"));
	public static final StreamCodec<FriendlyByteBuf, FishingReelPayload> CODEC = StreamCodec.of(
		(buf, payload) -> buf.writeBoolean(payload.reeling()),
		buf -> new FishingReelPayload(buf.readBoolean()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
