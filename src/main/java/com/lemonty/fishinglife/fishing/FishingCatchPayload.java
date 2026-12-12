package com.lemonty.fishinglife.fishing;

import com.lemonty.fishinglife.FishingLife;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// Server -> client: hasil satu sesi memancing untuk kartu hasil di HUD
// (nama ikan, tier, berat, panjang, kategori ukuran, harga, waktu fight,
// rekor pribadi) atau alasan gagal yang jelas (hook-set meleset, senar
// putus, ikan kabur, landing gagal). reasonKey = lang key alasan bila
// success=false; untuk sukses berisi lang key kategori ukuran.
public record FishingCatchPayload(boolean success, String speciesId, int tier, float weightKg,
		int lengthCm, String reasonKey, int price, float fightSeconds, boolean shiny,
		boolean legendary, boolean newRecord) implements CustomPacketPayload {
	public static final Type<FishingCatchPayload> TYPE = new Type<>(FishingLife.id("fishing_catch"));
	public static final StreamCodec<FriendlyByteBuf, FishingCatchPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeBoolean(payload.success());
				buf.writeUtf(payload.speciesId());
				buf.writeInt(payload.tier());
				buf.writeFloat(payload.weightKg());
				buf.writeInt(payload.lengthCm());
				buf.writeUtf(payload.reasonKey());
				buf.writeInt(payload.price());
				buf.writeFloat(payload.fightSeconds());
				buf.writeBoolean(payload.shiny());
				buf.writeBoolean(payload.legendary());
				buf.writeBoolean(payload.newRecord());
			},
			buf -> new FishingCatchPayload(buf.readBoolean(), buf.readUtf(), buf.readInt(), buf.readFloat(),
					buf.readInt(), buf.readUtf(), buf.readInt(), buf.readFloat(), buf.readBoolean(),
					buf.readBoolean(), buf.readBoolean()));

	public static FishingCatchPayload failure(final String reasonKey) {
		return new FishingCatchPayload(false, "", 0, 0.0f, 0, reasonKey, 0, 0.0f, false, false, false);
	}

	public static FishingCatchPayload caught(final String speciesId, final int tier, final double weightKg,
			final int lengthCm, final String sizeCategoryKey, final int price, final float fightSeconds,
			final boolean shiny, final boolean legendary, final boolean newRecord) {
		return new FishingCatchPayload(true, speciesId, tier, (float) weightKg, lengthCm, sizeCategoryKey,
				price, fightSeconds, shiny, legendary, newRecord);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
