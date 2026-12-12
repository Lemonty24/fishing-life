package com.lemonty.fishinglife.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

// HUD minigame memancing: dua bar tengah-bawah — Fish Progress (hijau→biru)
// dan Line Tension (hijau→kuning→merah). Hanya muncul saat sesi aktif
// (92px di atas bawah layar supaya tidak menabrak hotbar/bar haus).
public final class FishingMinigameBarElement implements HudElement {
	private static final int BAR_W = 160;
	private static final int BAR_H = 6;
	private static final int BG_COLOR = 0xAA000000;
	private static final int BORDER_COLOR = 0xFF3A3A3A;

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		// Charge bar charged-cast (keybind opsional) di posisi yang sama.
		if (ClientFishing.charging() && player != null && !player.isSpectator()) {
			final int centerX = graphics.guiWidth() / 2;
			final int bottom = graphics.guiHeight() - 92;
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.cast_power"), centerX, bottom, 0xFFFFFFFF);
			drawBar(graphics, centerX, bottom + 10, ClientFishing.chargePower() * 100.0f,
					castPowerColor(ClientFishing.chargePower()));
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.accuracy"), centerX, bottom + 22, 0xFFFFFFFF);
			drawAccuracyBar(graphics, centerX, bottom + 32);
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.cast_hint"), centerX, bottom + 44, 0xFFAAAAAA);
			return;
		}
		if (!true || !ClientFishing.active()) {
			return;
		}
		// Creative tetap ditampilkan: sesi server jalan juga di kreatif, dan
		// tester mengambil rod dari creative tab — tanpa bar ini tidak ada
		// feedback sama sekali (senar putus/reset terlihat tiba-tiba).
		if (player == null || player.isSpectator()) {
			return;
		}
		final int centerX = graphics.guiWidth() / 2;
		final int bottom = graphics.guiHeight() - 92;
		final float progress = ClientFishing.progress();
		final float tension = ClientFishing.tension();
		final int phase = ClientFishing.state();
		if (phase == 0) {
			String bobberKey = switch (ClientFishing.bobberState()) {
				case 1 -> "hud.fishing_life.fishing.bobber_nibble";
				case 2 -> "hud.fishing_life.fishing.bobber_bite";
				default -> "hud.fishing_life.fishing.bobber_idle";
			};
			int bobberColor = ClientFishing.bobberState() == 2 ? 0xFFFF5555
					: ClientFishing.bobberState() == 1 ? 0xFFFFFF55 : 0xFFAAAAAA;
			graphics.centeredText(minecraft.font, Component.translatable(bobberKey), centerX, bottom, bobberColor);
			return;
		}
		if (phase == 1) {
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.hookset"), centerX, bottom, 0xFFFF5555);
			drawBar(graphics, centerX, bottom + 10, ClientFishing.timer01() * 100.0f, 0xFFFF4040);
			return;
		}
		if (phase == 3) {
			boolean flash = (System.currentTimeMillis() / 350L) % 2L == 0L;
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.landing", Component.literal("X")),
				centerX, bottom, flash ? 0xFFFFD700 : 0xFFFFFFFF);
			drawBar(graphics, centerX, bottom + 10, ClientFishing.timer01() * 100.0f, 0xFFFFD700);
			return;
		}
		// Fase fight (2): stamina di paling atas, lalu progress lama (kompat animasi).
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.stamina"), centerX, bottom - 22, 0xFFFFFFFF);
		drawBar(graphics, centerX, bottom - 12, ClientFishing.stamina01() * 100.0f, 0xFF40E080);

		// Progress bar (label di atas bar)
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.progress"), centerX, bottom, 0xFFFFFFFF);
		drawBar(graphics, centerX, bottom + 10, progress, progressColor(progress));

		// Tension bar (di bawah progress)
		final int tensionLabelY = bottom + 22;
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.tension"), centerX, tensionLabelY, 0xFFFFFFFF);
		drawBar(graphics, centerX, tensionLabelY + 10, tension, tensionColor(tension));

		// Timing bar: marker putih bergerak bolak-balik; tahan klik kanan saat
		// marker di zona hijau = progress cepat & tension rendah.
		final int timingLabelY = tensionLabelY + 22;
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.timing"), centerX, timingLabelY, 0xFFFFFFFF);
		drawTimingBar(graphics, centerX, timingLabelY + 10);

		// Petunjuk ritme di bawah timing (dulu pemain tidak pernah diberi tahu
		// harus memulsa klik kanan; ditahan terus selalu garansi senar putus).
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.hint"), centerX, timingLabelY + 22, 0xFFAAAAAA);
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.drag",
					Math.round(ClientFishing.drag() * 100.0f)),
			centerX, timingLabelY + 34, 0xFFCCCCCC);
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.distance"),
			centerX, timingLabelY + 46, 0xFFCCCCCC);
		drawBar(graphics, centerX, timingLabelY + 56, ClientFishing.distance01() * 100.0f, 0xFFFF9040);
	}

	private static void drawTimingBar(final GuiGraphicsExtractor graphics, final int centerX, final int y) {
		final int x0 = centerX - BAR_W / 2;
		final int x1 = centerX + BAR_W / 2;
		graphics.fill(x0 - 1, y - 1, x1 + 1, y + BAR_H + 1, BORDER_COLOR);
		graphics.fill(x0, y, x1, y + BAR_H, BG_COLOR);
		final int zoneX0 = x0 + (int) (BAR_W * (ClientFishing.timingZoneMin() / 100.0f));
		final int zoneX1 = x0 + (int) (BAR_W * (ClientFishing.timingZoneMax() / 100.0f));
		graphics.fill(zoneX0, y, zoneX1, y + BAR_H, 0xFF40C040);
		final int markerX = x0 + (int) (BAR_W * (ClientFishing.timing() / 100.0f));
		graphics.fill(markerX - 1, y - 2, markerX + 1, y + BAR_H + 2, 0xFFFFFFFF);
	}

	// Bar akurasi lemparan: zona hijau di tengah (release di tengah = lemparan
	// paling akurat), marker putih = posisi kursor saat ini.
	private static void drawAccuracyBar(final GuiGraphicsExtractor graphics, final int centerX, final int y) {
		final int x0 = centerX - BAR_W / 2;
		final int x1 = centerX + BAR_W / 2;
		graphics.fill(x0 - 1, y - 1, x1 + 1, y + BAR_H + 1, BORDER_COLOR);
		graphics.fill(x0, y, x1, y + BAR_H, BG_COLOR);
		final int zoneX0 = x0 + (int) (BAR_W * 0.4f);
		final int zoneX1 = x0 + (int) (BAR_W * 0.6f);
		graphics.fill(zoneX0, y, zoneX1, y + BAR_H, 0xFF40C040);
		final int markerX = x0 + (int) (BAR_W * ClientFishing.accuracyCursor());
		graphics.fill(markerX - 1, y - 2, markerX + 1, y + BAR_H + 2, 0xFFFFFFFF);
	}

	private static void drawBar(final GuiGraphicsExtractor graphics, final int centerX, final int y,
			final float value, final int color) {
		final int x0 = centerX - BAR_W / 2;
		final int x1 = centerX + BAR_W / 2;
		graphics.fill(x0 - 1, y - 1, x1 + 1, y + BAR_H + 1, BORDER_COLOR);
		graphics.fill(x0, y, x1, y + BAR_H, BG_COLOR);
		final int filled = (int) (BAR_W * (value / 100.0f));
		if (filled > 0) {
			graphics.fill(x0, y, x0 + filled, y + BAR_H, color);
		}
	}

	// Biru (0) → emas (100) berdasarkan kekuatan charged-cast.
	private static int castPowerColor(final float power) {
		float t = Math.max(0.0f, Math.min(1.0f, power));
		int r = (int) (0x40 + (0xFF - 0x40) * t);
		int g = (int) (0x90 + (0xD0 - 0x90) * t);
		int b = (int) (0xFF - (0xFF - 0x30) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	// Hijau (0) → biru (100) berdasarkan catchProgress.
	private static int progressColor(final float value) {
		float t = value / 100.0f;
		int r = (int) (0x40 + (0x30 - 0x40) * t);
		int g = (int) (0xC0 + (0x90 - 0xC0) * t);
		int b = (int) (0x40 + (0xFF - 0x40) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	// Hijau (0) → kuning (50) → merah (100) berdasarkan lineTension.
	private static int tensionColor(final float value) {
		float t = value / 100.0f;
		int r;
		int g;
		int b = 0x20;
		if (t < 0.5f) {
			float half = t * 2.0f;
			r = (int) (0x40 + (0xFF - 0x40) * half);
			g = (int) (0xC0 + (0xC0 - 0xC0) * half);
		} else {
			float half = (t - 0.5f) * 2.0f;
			r = 0xFF;
			g = (int) (0xC0 + (0x20 - 0xC0) * half);
		}
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}
}
