package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Dikirim server ke client: status minigame memancing (catchProgress &
// lineTension 0–100). active=false dikirim sekali saat sesi berakhir.
public record FishingSyncPayload(float progress, float tension, boolean active) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FishingSyncPayload> TYPE =
		new CustomPacketPayload.Type<>(FishingLife.id("fishing_sync"));
	public static final StreamCodec<FriendlyByteBuf, FishingSyncPayload> CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeFloat(payload.progress());
			buf.writeFloat(payload.tension());
			buf.writeBoolean(payload.active());
		},
		buf -> new FishingSyncPayload(buf.readFloat(), buf.readFloat(), buf.readBoolean()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
