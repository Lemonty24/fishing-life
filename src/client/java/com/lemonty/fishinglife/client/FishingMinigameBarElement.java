package com.lemonty.fishinglife.client;

import com.lemonty.fishinglife.fishing.FishingCatchPayload;
import com.lemonty.fishinglife.fishing.FishConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

// HUD minigame memancing: jangkar di tengah layar (bawah crosshair), BUKAN
// di bawah layar — bar lama di guiHeight-92 tertutup overlay kontrol layar
// sentuh (launcher mobile) sehingga pemain sentuh tidak melihat apa pun.
// Elemen: cast power + accuracy (charging), label tunggu/gigit, window
// hook-set, stamina + tension + jarak + drag + status ikan (Calm/Run/Jump)
// saat fight, prompt landing, dan kartu hasil tangkap/gagal (catch card).
// Bar timing lama dihapus: server tidak pernah memakainya (hanya kosmetik).
public final class FishingMinigameBarElement implements HudElement {
	private static final int BAR_W = 200;
	private static final int BAR_H = 8;
	private static final int BG_COLOR = 0xAA000000;
	private static final int BORDER_COLOR = 0xFF3A3A3A;

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		if (player == null || player.isSpectator()) {
			return;
		}
		final int centerX = graphics.guiWidth() / 2;
		final int anchorY = graphics.guiHeight() / 2 + 40;
		// Kartu hasil digambar setelah sesi selesai (active=false), jadi
		// sebelum gate active — juga saat tidak charging.
		drawCatchCard(graphics, minecraft, centerX);
		// Charge bar charged-cast (keybind opsional R) di jangkar yang sama.
		if (ClientFishing.charging()) {
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.cast_power"), centerX, anchorY, 0xFFFFFFFF);
			drawBar(graphics, centerX, anchorY + 11, ClientFishing.chargePower() * 100.0f,
					castPowerColor(ClientFishing.chargePower()));
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.accuracy"), centerX, anchorY + 24, 0xFFFFFFFF);
			drawAccuracyBar(graphics, centerX, anchorY + 35);
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.cast_hint"), centerX, anchorY + 47, 0xFFAAAAAA);
			return;
		}
		if (!ClientFishing.active()) {
			return;
		}
		// Creative tetap ditampilkan: sesi server jalan juga di kreatif, dan
		// tester mengambil rod dari creative tab — tanpa bar ini tidak ada
		// feedback sama sekali (senar putus/reset terlihat tiba-tiba).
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
			graphics.centeredText(minecraft.font, Component.translatable(bobberKey), centerX, anchorY, bobberColor);
			return;
		}
		if (phase == 1) {
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.hookset"), centerX, anchorY, 0xFFFF5555);
			drawBar(graphics, centerX, anchorY + 11, ClientFishing.timer01() * 100.0f, 0xFFFF4040);
			return;
		}
		if (phase == 3) {
			boolean flash = (System.currentTimeMillis() / 350L) % 2L == 0L;
			graphics.centeredText(minecraft.font,
				Component.translatable("hud.fishing_life.fishing.landing", Component.literal("X / tap use")),
				centerX, anchorY, flash ? 0xFFFFD700 : 0xFFFFFFFF);
			drawBar(graphics, centerX, anchorY + 11, ClientFishing.timer01() * 100.0f, 0xFFFFD700);
			return;
		}
		// Fase fight (2): nama ikan + status, stamina, tension, jarak, drag.
		int y = anchorY - 44;
		String speciesId = FishConfig.idAt(ClientFishing.speciesIdx());
		if (speciesId != null) {
			graphics.centeredText(minecraft.font,
				Component.translatable("item.fishing_life.raw_" + speciesId)
					.append(Component.literal(" (Tier " + ClientFishing.fishTier() + ")")),
				centerX, y, 0xFFFFFFFF);
			y += 12;
		}
		String fishStateKey = switch (ClientFishing.fishState()) {
			case 1 -> "hud.fishing_life.fishing.fish_run";
			case 2 -> "hud.fishing_life.fishing.fish_jump";
			default -> "hud.fishing_life.fishing.fish_calm";
		};
		int fishStateColor = switch (ClientFishing.fishState()) {
			case 1 -> 0xFFFF9040;
			case 2 -> 0xFFFFFF55;
			default -> 0xFFAAAAAA;
		};
		graphics.centeredText(minecraft.font, Component.translatable(fishStateKey), centerX, y, fishStateColor);
		y += 14;

		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.stamina"), centerX, y, 0xFFFFFFFF);
		drawBar(graphics, centerX, y + 11, ClientFishing.stamina01() * 100.0f, 0xFF40E080);
		y += 33;

		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.tension"), centerX, y, 0xFFFFFFFF);
		drawBar(graphics, centerX, y + 11, tension, tensionColor(tension));
		y += 33;

		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.distance"), centerX, y, 0xFFFFFFFF);
		drawBar(graphics, centerX, y + 11, ClientFishing.distance01() * 100.0f, 0xFFFF9040);
		y += 33;

		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.hint"), centerX, y, 0xFFAAAAAA);
		y += 12;
		graphics.centeredText(minecraft.font,
			Component.translatable("hud.fishing_life.fishing.drag",
					Math.round(ClientFishing.drag() * 100.0f)),
			centerX, y, 0xFFCCCCCC);
	}

	// Panel hasil di sepertiga atas layar: sukses = nama/tier/berat/panjang/
	// kategori/harga/waktu fight (+ rekor/shiny/legendary), gagal = alasan.
	private static void drawCatchCard(final GuiGraphicsExtractor graphics, final Minecraft minecraft,
			final int centerX) {
		FishingCatchPayload card = ClientFishing.catchCard();
		if (card == null) {
			return;
		}
		java.util.List<Component> lines = new java.util.ArrayList<>();
		int titleColor;
		if (card.success()) {
			titleColor = 0xFFFFD700;
			lines.add(Component.translatable("hud.fishing_life.fishing.card_caught")
					.withStyle(net.minecraft.ChatFormatting.GOLD));
			lines.add(Component.translatable("hud.fishing_life.fishing.card_line1",
					Component.translatable("item.fishing_life.raw_" + card.speciesId()),
					String.valueOf(card.tier())));
			lines.add(Component.translatable("hud.fishing_life.fishing.card_stats",
					String.format(java.util.Locale.ROOT, "%.2f", card.weightKg()),
					String.valueOf(card.lengthCm()),
					Component.translatable(card.reasonKey()),
					String.valueOf(card.price())));
			lines.add(Component.translatable("hud.fishing_life.fishing.card_fight",
					String.format(java.util.Locale.ROOT, "%.1f", card.fightSeconds())));
			if (card.newRecord()) {
				lines.add(Component.translatable("hud.fishing_life.fishing.card_record")
						.withStyle(net.minecraft.ChatFormatting.YELLOW, net.minecraft.ChatFormatting.BOLD));
			}
			if (card.shiny()) {
				lines.add(Component.translatable("hud.fishing_life.fishing.card_shiny")
						.withStyle(net.minecraft.ChatFormatting.AQUA));
			}
			if (card.legendary()) {
				lines.add(Component.translatable("hud.fishing_life.fishing.card_legendary")
						.withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE, net.minecraft.ChatFormatting.BOLD));
			}
		} else {
			titleColor = 0xFFFF5555;
			lines.add(Component.translatable("hud.fishing_life.fishing.card_failed")
					.withStyle(net.minecraft.ChatFormatting.RED));
			lines.add(Component.translatable(card.reasonKey()));
		}
		int textW = 0;
		for (Component line : lines) {
			textW = Math.max(textW, minecraft.font.width(line));
		}
		int panelW = Math.max(180, textW + 20);
		int panelH = lines.size() * 12 + 14;
		int topY = graphics.guiHeight() / 3;
		int x0 = centerX - panelW / 2;
		graphics.fill(x0, topY, x0 + panelW, topY + panelH, 0xD9101010);
		graphics.fill(x0, topY, x0 + panelW, topY + 1, titleColor);
		graphics.fill(x0, topY + panelH - 1, x0 + panelW, topY + panelH, titleColor);
		int y = topY + 7;
		for (Component line : lines) {
			graphics.centeredText(minecraft.font, line, centerX, y, 0xFFFFFFFF);
			y += 12;
		}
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
