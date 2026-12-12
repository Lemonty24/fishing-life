package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Dikirim server ke client saat jurnal dipakai: jumlah, ukuran terbesar,
// dan jumlah shiny per ikan (10 spesies sejak v0.3), total tangkapan, dan
// status quest aktif (indeks ikan, progres, kebutuhan).
public record FishingJournalPayload(int[] counts, int[] bests, int[] shinies, int total,
		int questFishIdx, int questProgress, int questNeeded) implements CustomPacketPayload {
	// Jumlah spesies di jurnal (harus sama dengan ModItems.FISH_RAW).
	public static final int SPECIES = 10;

	public static final CustomPacketPayload.Type<FishingJournalPayload> TYPE =
		new CustomPacketPayload.Type<>(FishingLife.id("fishing_journal"));
	public static final StreamCodec<FriendlyByteBuf, FishingJournalPayload> CODEC = StreamCodec.of(
		(buf, payload) -> {
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.counts()[i]);
			}
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.bests()[i]);
			}
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.shinies()[i]);
			}
			buf.writeVarInt(payload.total());
			buf.writeVarInt(payload.questFishIdx());
			buf.writeVarInt(payload.questProgress());
			buf.writeVarInt(payload.questNeeded());
		},
		buf -> {
			int[] counts = new int[SPECIES];
			int[] bests = new int[SPECIES];
			int[] shinies = new int[SPECIES];
			for (int i = 0; i < SPECIES; i++) {
				counts[i] = buf.readVarInt();
			}
			for (int i = 0; i < SPECIES; i++) {
				bests[i] = buf.readVarInt();
			}
			for (int i = 0; i < SPECIES; i++) {
				shinies[i] = buf.readVarInt();
			}
			return new FishingJournalPayload(counts, bests, shinies, buf.readVarInt(),
					buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
		});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
