package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Dikirim server ke client saat jurnal dipakai: jumlah, rekor berat (gram),
// rekor panjang ikan terberat (cm), dan jumlah shiny per spesies (23
// spesies daftar baru), total tangkapan, dan status quest aktif (indeks
// registry baru, progres, kebutuhan).
public record FishingJournalPayload(int[] counts, int[] bestWeightsG, int[] bestLengths, int[] shinies,
		int total, int questFishIdx, int questProgress, int questNeeded,
		int legendaryCount, int legendaryBest) implements CustomPacketPayload {
	// Jumlah spesies di jurnal (harus sama dengan ModItems.SPECIES_IDS).
	public static final int SPECIES = 23;

	public static final CustomPacketPayload.Type<FishingJournalPayload> TYPE =
		new CustomPacketPayload.Type<>(FishingLife.id("fishing_journal"));
	public static final StreamCodec<FriendlyByteBuf, FishingJournalPayload> CODEC = StreamCodec.of(
		(buf, payload) -> {
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.counts()[i]);
			}
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.bestWeightsG()[i]);
			}
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.bestLengths()[i]);
			}
			for (int i = 0; i < SPECIES; i++) {
				buf.writeVarInt(payload.shinies()[i]);
			}
			buf.writeVarInt(payload.total());
			buf.writeVarInt(payload.questFishIdx());
			buf.writeVarInt(payload.questProgress());
			buf.writeVarInt(payload.questNeeded());
			buf.writeVarInt(payload.legendaryCount());
			buf.writeVarInt(payload.legendaryBest());
		},
		buf -> {
			int[] counts = new int[SPECIES];
			int[] bestWeightsG = new int[SPECIES];
			int[] bestLengths = new int[SPECIES];
			int[] shinies = new int[SPECIES];
			for (int i = 0; i < SPECIES; i++) {
				counts[i] = buf.readVarInt();
			}
			for (int i = 0; i < SPECIES; i++) {
				bestWeightsG[i] = buf.readVarInt();
			}
			for (int i = 0; i < SPECIES; i++) {
				bestLengths[i] = buf.readVarInt();
			}
			for (int i = 0; i < SPECIES; i++) {
				shinies[i] = buf.readVarInt();
			}
			return new FishingJournalPayload(counts, bestWeightsG, bestLengths, shinies, buf.readVarInt(),
					buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
					buf.readVarInt(), buf.readVarInt());
		});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
