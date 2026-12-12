package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.fishing.FishConfig;
import com.lemonty.fishinglife.fishing.FishingJournalPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// Layar Jurnal Koleksi: daftar ikan (jumlah + rekor berat & panjang),
// total, quest aktif. Daftar baru 23 spesies ditampilkan dua kolom.
public class FishJournalScreen extends Screen {
	// Urutan harus sama dengan FishConfig.DEFAULTS / ModItems.SPECIES_IDS.
	private static final String[] FISH_NAMES = {"redfin_pickerel", "black_crappie", "largemouth_bass",
			"walleye", "northern_snakehead", "lake_trout", "atlantic_salmon",
			"african_tigerfish", "skipjack_tuna", "albacore_tuna", "barracuda",
			"nile_perch", "blacktip_reef_shark", "dogtooth_tuna", "sturgeon", "giant_grouper",
			"swordfish", "bluefin_tuna", "blue_marlin", "mola_mola",
			"great_white_shark", "whale_shark", "blue_whale"};

	private final List<Component> entries = new ArrayList<>();
	private final Component totalLine;
	private final Component questLine;
	private final int legendaryCount;
	private final int legendaryBest;

	public FishJournalScreen(final FishingJournalPayload payload) {
		super(Component.translatable("screen.fishing_life.journal.title"));
		totalLine = Component.translatable("screen.fishing_life.journal.total", payload.total());
		legendaryCount = payload.legendaryCount();
		legendaryBest = payload.legendaryBest();
		int limit = Math.min(FISH_NAMES.length, payload.counts().length);
		for (int i = 0; i < limit; i++) {
			net.minecraft.network.chat.MutableComponent entry = Component.translatable("screen.fishing_life.journal.entry",
					Component.translatable("item.fishing_life.raw_" + FISH_NAMES[i]),
					payload.counts()[i],
					FishConfig.formatWeight(payload.bestWeightsG()[i] / 1000.0),
					payload.bestLengths()[i]);
			if (i < payload.shinies().length && payload.shinies()[i] > 0) {
				entry = entry.append(Component.translatable(
						"screen.fishing_life.journal.shiny", payload.shinies()[i]));
			}
			entries.add(entry);
		}
		if (payload.questFishIdx() >= 0 && payload.questFishIdx() < FISH_NAMES.length) {
			questLine = Component.translatable("screen.fishing_life.journal.quest",
					payload.questProgress(), payload.questNeeded(),
					Component.translatable("item.fishing_life.raw_" + FISH_NAMES[payload.questFishIdx()]));
		} else {
			questLine = Component.translatable("screen.fishing_life.journal.no_quest");
		}
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX,
			final int mouseY, final float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xC0101010);
		final int rows = (entries.size() + 1) / 2;
		final int panelW = 480;
		final int panelH = 24 + rows * 12 + (legendaryCount > 0 ? 12 : 0) + 28;
		final int x0 = (graphics.guiWidth() - panelW) / 2;
		final int y0 = (graphics.guiHeight() - panelH) / 2;
		graphics.fill(x0, y0, x0 + panelW, y0 + panelH, 0xFFF3E5C0);
		graphics.fill(x0, y0, x0 + panelW, y0 + 1, 0xFF8A6D3B);
		graphics.centeredText(this.font, this.title, graphics.guiWidth() / 2, y0 + 8, 0xFF3B2A12);
		int y = y0 + 24;
		for (int r = 0; r < rows; r++) {
			graphics.centeredText(this.font, entries.get(r), x0 + panelW / 4, y, 0xFF2A1E08);
			int right = r + rows;
			if (right < entries.size()) {
				graphics.centeredText(this.font, entries.get(right), x0 + panelW * 3 / 4, y, 0xFF2A1E08);
			}
			y += 12;
		}
		if (legendaryCount > 0) {
			graphics.centeredText(this.font, Component.translatable("screen.fishing_life.journal.legendary",
					legendaryCount, legendaryBest), graphics.guiWidth() / 2, y, 0xFF2A1E08);
			y += 12;
		}
		graphics.centeredText(this.font, totalLine, graphics.guiWidth() / 2, y + 4, 0xFF2A1E08);
		graphics.centeredText(this.font, questLine, graphics.guiWidth() / 2, y + 16, 0xFF2A1E08);
	}
}
