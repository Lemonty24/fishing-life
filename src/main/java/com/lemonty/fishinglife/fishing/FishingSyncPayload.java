package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Dikirim server ke client: status minigame memancing (catchProgress &
// lineTension 0–100, posisi marker timing bar 0–100, zona sempurna
// timingZoneMin–timingZoneMax 0–100). active=false saat sesi berakhir.
public record FishingSyncPayload(float progress, float tension, float timing,
		float timingZoneMin, float timingZoneMax, boolean active) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FishingSyncPayload> TYPE =
		new CustomPacketPayload.Type<>(FishingLife.id("fishing_sync"));
	public static final StreamCodec<FriendlyByteBuf, FishingSyncPayload> CODEC = StreamCodec.of(
		(buf, payload) -> {
			buf.writeFloat(payload.progress());
			buf.writeFloat(payload.tension());
			buf.writeFloat(payload.timing());
			buf.writeFloat(payload.timingZoneMin());
			buf.writeFloat(payload.timingZoneMax());
			buf.writeBoolean(payload.active());
		},
		buf -> new FishingSyncPayload(buf.readFloat(), buf.readFloat(), buf.readFloat(),
				buf.readFloat(), buf.readFloat(), buf.readBoolean()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
