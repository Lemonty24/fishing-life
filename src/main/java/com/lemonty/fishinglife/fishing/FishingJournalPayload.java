package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Dikirim server ke client saat jurnal dipakai: jumlah & ukuran terbesar
// 6 ikan, total tangkapan, dan status quest aktif (indeks ikan, progres,
// kebutuhan). Client yang menerjemahkan nama ikan/koin.
public record FishingJournalPayload(int[] counts, int[] bests, int total,
		int questFishIdx, int questProgress, int questNeeded) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FishingJournalPayload> TYPE =
		new CustomPacketPayload.Type<>(FishingLife.id("fishing_journal"));
	public static final StreamCodec<FriendlyByteBuf, FishingJournalPayload> CODEC = StreamCodec.of(
		(buf, payload) -> {
			for (int i = 0; i < 6; i++) {
				buf.writeVarInt(payload.counts()[i]);
			}
			for (int i = 0; i < 6; i++) {
				buf.writeVarInt(payload.bests()[i]);
			}
			buf.writeVarInt(payload.total());
			buf.writeVarInt(payload.questFishIdx());
			buf.writeVarInt(payload.questProgress());
			buf.writeVarInt(payload.questNeeded());
		},
		buf -> {
			int[] counts = new int[6];
			int[] bests = new int[6];
			for (int i = 0; i < 6; i++) {
				counts[i] = buf.readVarInt();
			}
			for (int i = 0; i < 6; i++) {
				bests[i] = buf.readVarInt();
			}
			return new FishingJournalPayload(counts, bests, buf.readVarInt(),
					buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
		});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
