package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.fishing.FishingJournalPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// Layar Jurnal Koleksi: daftar ikan (jumlah + rekor cm), total, quest aktif.
public class FishJournalScreen extends Screen {
	private static final String[] FISH_NAMES = {"sardine", "bass", "catfish", "snapper", "tuna", "eel",
			"trout", "clownfish", "mudfish", "icefish"};

	private final List<Component> lines = new ArrayList<>();

	public FishJournalScreen(final FishingJournalPayload payload) {
		super(Component.translatable("screen.fishing_life.journal.title"));
		lines.add(Component.translatable("screen.fishing_life.journal.total", payload.total()));
		lines.add(Component.empty());
		for (int i = 0; i < FISH_NAMES.length; i++) {
			net.minecraft.network.chat.MutableComponent entry = Component.translatable("screen.fishing_life.journal.entry",
					Component.translatable("item.fishing_life.raw_" + FISH_NAMES[i]),
					payload.counts()[i], payload.bests()[i]);
			// Bintang emas bila pernah menangkap varian shiny spesies ini.
			if (i < payload.shinies().length && payload.shinies()[i] > 0) {
				entry = entry.append(Component.translatable(
						"screen.fishing_life.journal.shiny", payload.shinies()[i]));
			}
			lines.add(entry);
		}
		lines.add(Component.empty());
		// Ikan legendaris bos (v0.4) hanya tampil bila pernah tertangkap.
		if (payload.legendaryCount() > 0) {
			lines.add(Component.translatable("screen.fishing_life.journal.legendary",
					payload.legendaryCount(), payload.legendaryBest()));
			lines.add(Component.empty());
		}
		if (payload.questFishIdx() >= 0 && payload.questFishIdx() < FISH_NAMES.length) {
			lines.add(Component.translatable("screen.fishing_life.journal.quest",
					payload.questProgress(), payload.questNeeded(),
					Component.translatable("item.fishing_life.raw_" + FISH_NAMES[payload.questFishIdx()])));
		} else {
			lines.add(Component.translatable("screen.fishing_life.journal.no_quest"));
		}
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX,
			final int mouseY, final float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xC0101010);
		final int panelW = 260;
		final int panelH = 24 + lines.size() * 12 + 16;
		final int x0 = (graphics.guiWidth() - panelW) / 2;
		final int y0 = (graphics.guiHeight() - panelH) / 2;
		graphics.fill(x0, y0, x0 + panelW, y0 + panelH, 0xFFF3E5C0);
		graphics.fill(x0, y0, x0 + panelW, y0 + 1, 0xFF8A6D3B);
		graphics.centeredText(this.font, this.title, graphics.guiWidth() / 2, y0 + 8, 0xFF3B2A12);
		int y = y0 + 24;
		for (Component line : lines) {
			graphics.centeredText(this.font, line, graphics.guiWidth() / 2, y, 0xFF2A1E08);
			y += 12;
		}
	}
}
