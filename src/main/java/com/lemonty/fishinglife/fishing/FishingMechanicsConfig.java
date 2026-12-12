package com.lemonty.fishinglife.fishing;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lemonty.fishinglife.FishingLife;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Config mekanik memancing Fishing Planet-style (STEP 9): semua nilai cast,
// hook-set, tension, stamina, run/jump, drag/reel, landing, dan gear joran
// di config/fishing_life/fishing.json. Pola sama seperti FishConfig: file
// ditulis dari default saat pertama jalan, nilai hilang/invalid -> warn +
// fallback ke default, tidak pernah crash startup.
public final class FishingMechanicsConfig {
	// Gear per level joran (STEP 8): jarak lempar maks (blok), error akurasi
	// maks (0..1 sebagai pecahan), tension tali maks, kecepatan reel,
	// kekuatan drag. Joran upgraded selalu lebih baik dari versi dasarnya.
	public record RodGear(int level, double maxCastDistance, double castAccuracy,
			double maxLineTension, double reelSpeed, double dragStrength) {
	}

	// Semua nilai skalar mekanik (bukan per-joran).
	public record Settings(double castMeterSpeedTicks, double accuracySweepTicks,
			double maxErrorPercent, double minPower,
			double[] hooksetWindowSecByTier,
			double tensionWarning, double tensionDanger, double breakGraceSec,
			double[] staminaBaseByTier, double staminaPerWeightRatio,
			double[] runProbByTier, double runDurationMinSec, double runDurationMaxSec,
			double jumpProb, double jumpWeightThreshold,
			double[] fightTimeoutSecByTier, double slipChanceHighTension,
			double reelForce, double dragForce,
			double landingWindowSec, int landingNetTier, double landingEscapeChance,
			double biteBaseChancePerTick, double baitOffChance) {
	}

	private static Settings defaultSettings() {
		return new Settings(
				40.0, 50.0, 8.0, 0.1,
				new double[]{0.6, 0.53, 0.46, 0.39, 0.32, 0.25},
				0.6, 0.85, 1.5,
				new double[]{18, 24, 32, 42, 55, 70}, 25.0,
				new double[]{0.25, 0.30, 0.35, 0.40, 0.45, 0.50}, 1.0, 4.0,
				0.25, 0.5,
				new double[]{120, 150, 180, 220, 260, 300}, 0.001,
				1.0, 1.0,
				1.5, 5, 0.25,
				0.004, 0.5);
	}

	private static Map<Integer, RodGear> defaultGears() {
		Map<Integer, RodGear> gears = new LinkedHashMap<>();
		gears.put(1, new RodGear(1, 12, 0.08, 100, 0.7, 0.8));
		gears.put(5, new RodGear(5, 16, 0.07, 120, 0.85, 0.9));
		gears.put(10, new RodGear(10, 20, 0.06, 145, 0.95, 1.0));
		gears.put(14, new RodGear(14, 23, 0.055, 165, 1.0, 1.05));
		gears.put(18, new RodGear(18, 26, 0.05, 190, 1.1, 1.1));
		gears.put(22, new RodGear(22, 29, 0.045, 215, 1.2, 1.15));
		gears.put(28, new RodGear(28, 33, 0.04, 245, 1.35, 1.2));
		gears.put(34, new RodGear(34, 37, 0.035, 275, 1.5, 1.25));
		gears.put(40, new RodGear(40, 42, 0.03, 320, 1.7, 1.3));
		return gears;
	}

	private static volatile Settings current = defaultSettings();
	private static volatile Map<Integer, RodGear> gears = Map.copyOf(defaultGears());

	private FishingMechanicsConfig() {
	}

	public static Settings settings() {
		return current;
	}

	// Gear untuk level joran: exact, else level terdekat di bawahnya, else level 1.
	public static RodGear gearForLevel(final int rodLevel) {
		Map<Integer, RodGear> map = gears;
		RodGear exact = map.get(rodLevel);
		if (exact != null) {
			return exact;
		}
		RodGear best = null;
		for (Map.Entry<Integer, RodGear> entry : map.entrySet()) {
			if (entry.getKey() <= rodLevel && (best == null || entry.getKey() > best.level())) {
				best = entry.getValue();
			}
		}
		return best != null ? best : map.getOrDefault(1, new RodGear(1, 12, 0.08, 100, 0.7, 0.8));
	}

	public static double hooksetWindowSec(final int tier) {
		return byTier(current.hooksetWindowSecByTier(), tier, 0.6);
	}

	public static double fightTimeoutSec(final int tier) {
		return byTier(current.fightTimeoutSecByTier(), tier, 120.0);
	}

	public static double runProb(final int tier) {
		return byTier(current.runProbByTier(), tier, 0.25);
	}

	public static double staminaMax(final int tier, final double weightRatio) {
		double base = byTier(current.staminaBaseByTier(), tier, 18.0);
		return base + current.staminaPerWeightRatio() * Math.max(0.0, Math.min(2.0, weightRatio));
	}

	private static double byTier(final double[] values, final int tier, final double fallback) {
		int idx = Math.max(1, Math.min(6, tier)) - 1;
		return values != null && idx < values.length ? values[idx] : fallback;
	}

	public static synchronized void load() {
		Path file = FabricLoader.getInstance().getConfigDir()
				.resolve("fishing_life").resolve("fishing.json");
		try {
			if (!Files.exists(file)) {
				Files.createDirectories(file.getParent());
				Files.writeString(file, defaultJson());
				FishingLife.LOGGER.info("Wrote default fishing mechanics config to {}", file);
				return;
			}
			String text = Files.readString(file);
			JsonElement parsed = JsonParser.parseString(text);
			if (!parsed.isJsonObject()) {
				FishingLife.LOGGER.warn("Config mekanik memancing {} bukan JSON object, memakai default", file);
				return;
			}
			JsonObject root = parsed.getAsJsonObject();
			current = sanitize(root, defaultSettings());
			gears = sanitizeGears(root, defaultGears());
			FishingLife.LOGGER.info("Loaded fishing mechanics config from {}", file);
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Gagal memuat config mekanik memancing {}, memakai default: {}",
					file, t.toString());
		}
	}

	private static Settings sanitize(final JsonObject root, final Settings fb) {
		JsonObject cast = section(root, "cast");
		JsonObject hookset = section(root, "hookset");
		JsonObject tension = section(root, "tension");
		JsonObject stamina = section(root, "stamina");
		JsonObject run = section(root, "run");
		JsonObject jump = section(root, "jump");
		JsonObject fight = section(root, "fight");
		JsonObject landing = section(root, "landing");
		JsonObject waiting = section(root, "waiting");
		return new Settings(
				positive(dbl(cast, "meter_speed_ticks", fb.castMeterSpeedTicks()), fb.castMeterSpeedTicks(), "cast.meter_speed_ticks"),
				positive(dbl(cast, "accuracy_sweep_ticks", fb.accuracySweepTicks()), fb.accuracySweepTicks(), "cast.accuracy_sweep_ticks"),
				clamp(dbl(cast, "max_error_percent", fb.maxErrorPercent()), 0.0, 25.0, fb.maxErrorPercent(), "cast.max_error_percent"),
				clamp(dbl(cast, "min_power", fb.minPower()), 0.0, 1.0, fb.minPower(), "cast.min_power"),
				arr(dblArr(hookset, "window_seconds_by_tier"), fb.hooksetWindowSecByTier(), 6, 0.05, 5.0, "hookset.window_seconds_by_tier"),
				clamp(dbl(tension, "warning_fraction", fb.tensionWarning()), 0.05, 0.95, fb.tensionWarning(), "tension.warning_fraction"),
				clamp(dbl(tension, "danger_fraction", fb.tensionDanger()), 0.05, 1.0, fb.tensionDanger(), "tension.danger_fraction"),
				positive(dbl(tension, "break_grace_seconds", fb.breakGraceSec()), fb.breakGraceSec(), "tension.break_grace_seconds"),
				arr(dblArr(stamina, "base_by_tier"), fb.staminaBaseByTier(), 6, 1.0, 1000.0, "stamina.base_by_tier"),
				nonNeg(dbl(stamina, "per_weight_ratio", fb.staminaPerWeightRatio()), fb.staminaPerWeightRatio(), "stamina.per_weight_ratio"),
				arr(dblArr(run, "prob_by_tier"), fb.runProbByTier(), 6, 0.0, 1.0, "run.prob_by_tier"),
				positive(dbl(run, "duration_min_seconds", fb.runDurationMinSec()), fb.runDurationMinSec(), "run.duration_min_seconds"),
				positive(dbl(run, "duration_max_seconds", fb.runDurationMaxSec()), fb.runDurationMaxSec(), "run.duration_max_seconds"),
				clamp(dbl(jump, "prob", fb.jumpProb()), 0.0, 1.0, fb.jumpProb(), "jump.prob"),
				clamp(dbl(jump, "weight_threshold", fb.jumpWeightThreshold()), 0.0, 1.0, fb.jumpWeightThreshold(), "jump.weight_threshold"),
				arr(dblArr(fight, "timeout_seconds_by_tier"), fb.fightTimeoutSecByTier(), 6, 5.0, 3600.0, "fight.timeout_seconds_by_tier"),
				clamp(dbl(fight, "slip_chance_high_tension", fb.slipChanceHighTension()), 0.0, 0.1, fb.slipChanceHighTension(), "fight.slip_chance_high_tension"),
				positive(dbl(fight, "reel_force", fb.reelForce()), fb.reelForce(), "fight.reel_force"),
				positive(dbl(fight, "drag_force", fb.dragForce()), fb.dragForce(), "fight.drag_force"),
				positive(dbl(landing, "window_seconds", fb.landingWindowSec()), fb.landingWindowSec(), "landing.window_seconds"),
				clampInt(i32(landing, "net_required_tier", fb.landingNetTier()), 1, 6, fb.landingNetTier(), "landing.net_required_tier"),
				clamp(dbl(landing, "escape_chance_on_miss", fb.landingEscapeChance()), 0.0, 1.0, fb.landingEscapeChance(), "landing.escape_chance_on_miss"),
				clamp(dbl(waiting, "bite_base_chance_per_tick", fb.biteBaseChancePerTick()), 0.0, 0.1, fb.biteBaseChancePerTick(), "waiting.bite_base_chance_per_tick"),
				clamp(dbl(waiting, "bait_off_chance", fb.baitOffChance()), 0.0, 1.0, fb.baitOffChance(), "waiting.bait_off_chance"));
	}

	private static Map<Integer, RodGear> sanitizeGears(final JsonObject root,
			final Map<Integer, RodGear> fallback) {
		JsonObject rods = root.has("rods") && root.get("rods").isJsonObject()
				? root.getAsJsonObject("rods") : null;
		if (rods == null) {
			return Map.copyOf(fallback);
		}
		Map<Integer, RodGear> result = new LinkedHashMap<>(fallback);
		for (Map.Entry<String, JsonElement> entry : rods.entrySet()) {
			int level;
			try {
				level = Integer.parseInt(entry.getKey());
			} catch (NumberFormatException ex) {
				FishingLife.LOGGER.warn("Config mekanik: key rods '{}' bukan level angka, dilewati", entry.getKey());
				continue;
			}
			if (!entry.getValue().isJsonObject()) {
				FishingLife.LOGGER.warn("Config mekanik: rods.{} bukan object, dilewati", entry.getKey());
				continue;
			}
			RodGear fb = fallback.getOrDefault(level, gearForLevelFallback(fallback, level));
			JsonObject o = entry.getValue().getAsJsonObject();
			result.put(level, new RodGear(level,
					positive(dbl(o, "max_cast_distance", fb.maxCastDistance()), fb.maxCastDistance(), "rods." + level + ".max_cast_distance"),
					clamp(dbl(o, "cast_accuracy", fb.castAccuracy()), 0.0, 0.5, fb.castAccuracy(), "rods." + level + ".cast_accuracy"),
					positive(dbl(o, "max_line_tension", fb.maxLineTension()), fb.maxLineTension(), "rods." + level + ".max_line_tension"),
					positive(dbl(o, "reel_speed", fb.reelSpeed()), fb.reelSpeed(), "rods." + level + ".reel_speed"),
					positive(dbl(o, "drag_strength", fb.dragStrength()), fb.dragStrength(), "rods." + level + ".drag_strength")));
		}
		return Map.copyOf(result);
	}

	private static RodGear gearForLevelFallback(final Map<Integer, RodGear> fallback, final int level) {
		RodGear best = fallback.get(1);
		for (RodGear gear : fallback.values()) {
			if (gear.level() <= level && (best == null || gear.level() > best.level())) {
				best = gear;
			}
		}
		return best != null ? best : new RodGear(1, 12, 0.08, 100, 0.7, 0.8);
	}

	private static JsonObject section(final JsonObject root, final String name) {
		if (root.has(name) && root.get(name).isJsonObject()) {
			return root.getAsJsonObject(name);
		}
		return null;
	}

	private static double dbl(final JsonObject obj, final String key, final double fallback) {
		if (obj == null || !obj.has(key)) {
			return fallback;
		}
		try {
			double value = obj.get(key).getAsDouble();
			return Double.isFinite(value) ? value : fallback;
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Config mekanik: '{}' tidak valid, memakai default {}", key, fallback);
			return fallback;
		}
	}

	private static int i32(final JsonObject obj, final String key, final int fallback) {
		if (obj == null || !obj.has(key)) {
			return fallback;
		}
		try {
			return obj.get(key).getAsInt();
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Config mekanik: '{}' tidak valid, memakai default {}", key, fallback);
			return fallback;
		}
	}

	private static double[] dblArr(final JsonObject obj, final String key) {
		if (obj == null || !obj.has(key) || !obj.get(key).isJsonArray()) {
			return null;
		}
		JsonArray array = obj.getAsJsonArray(key);
		double[] values = new double[array.size()];
		for (int i = 0; i < array.size(); i++) {
			try {
				values[i] = array.get(i).getAsDouble();
			} catch (Throwable t) {
				return null;
			}
		}
		return values;
	}

	private static double[] arr(final double[] values, final double[] fallback, final int size,
			final double min, final double max, final String name) {
		if (values == null || values.length != size) {
			if (values != null) {
				FishingLife.LOGGER.warn("Config mekanik: '{}' harus {} angka, memakai default", name, size);
			}
			return fallback.clone();
		}
		double[] result = values.clone();
		for (int i = 0; i < result.length; i++) {
			if (!Double.isFinite(result[i]) || result[i] < min || result[i] > max) {
				FishingLife.LOGGER.warn("Config mekanik: '{}[{}]={}' di luar rentang, memakai default", name, i, result[i]);
				result[i] = fallback[i];
			}
		}
		return result;
	}

	private static double positive(final double value, final double fallback, final String name) {
		if (value <= 0) {
			FishingLife.LOGGER.warn("Config mekanik: '{}' harus > 0, memakai default {}", name, fallback);
			return fallback;
		}
		return value;
	}

	private static double nonNeg(final double value, final double fallback, final String name) {
		if (value < 0) {
			FishingLife.LOGGER.warn("Config mekanik: '{}' harus >= 0, memakai default {}", name, fallback);
			return fallback;
		}
		return value;
	}

	private static double clamp(final double value, final double min, final double max,
			final double fallback, final String name) {
		if (value < min || value > max) {
			FishingLife.LOGGER.warn("Config mekanik: '{}'={} di luar rentang, memakai default {}", name, value, fallback);
			return fallback;
		}
		return value;
	}

	private static int clampInt(final int value, final int min, final int max,
			final int fallback, final String name) {
		if (value < min || value > max) {
			FishingLife.LOGGER.warn("Config mekanik: '{}'={} di luar rentang, memakai default {}", name, value, fallback);
			return fallback;
		}
		return value;
	}

	private static String defaultJson() {
		Settings s = defaultSettings();
		Map<Integer, RodGear> defaults = defaultGears();
		JsonObject root = new JsonObject();
		root.addProperty("_comment",
				"TODO: nilai mekanik Fishing Planet-style; edit lalu restart server. Gear per level joran: "
						+ "max_cast_distance (blok), cast_accuracy (error maks), max_line_tension, reel_speed, drag_strength.");
		JsonObject cast = new JsonObject();
		cast.addProperty("meter_speed_ticks", s.castMeterSpeedTicks());
		cast.addProperty("accuracy_sweep_ticks", s.accuracySweepTicks());
		cast.addProperty("max_error_percent", s.maxErrorPercent());
		cast.addProperty("min_power", s.minPower());
		root.add("cast", cast);
		root.add("hookset", tierArray("window_seconds_by_tier", s.hooksetWindowSecByTier()));
		JsonObject tension = new JsonObject();
		tension.addProperty("warning_fraction", s.tensionWarning());
		tension.addProperty("danger_fraction", s.tensionDanger());
		tension.addProperty("break_grace_seconds", s.breakGraceSec());
		root.add("tension", tension);
		JsonObject stamina = tierArray("base_by_tier", s.staminaBaseByTier());
		stamina.addProperty("per_weight_ratio", s.staminaPerWeightRatio());
		root.add("stamina", stamina);
		JsonObject run = tierArray("prob_by_tier", s.runProbByTier());
		run.addProperty("duration_min_seconds", s.runDurationMinSec());
		run.addProperty("duration_max_seconds", s.runDurationMaxSec());
		root.add("run", run);
		JsonObject jump = new JsonObject();
		jump.addProperty("prob", s.jumpProb());
		jump.addProperty("weight_threshold", s.jumpWeightThreshold());
		root.add("jump", jump);
		JsonObject fight = tierArray("timeout_seconds_by_tier", s.fightTimeoutSecByTier());
		fight.addProperty("slip_chance_high_tension", s.slipChanceHighTension());
		fight.addProperty("reel_force", s.reelForce());
		fight.addProperty("drag_force", s.dragForce());
		root.add("fight", fight);
		JsonObject landing = new JsonObject();
		landing.addProperty("window_seconds", s.landingWindowSec());
		landing.addProperty("net_required_tier", s.landingNetTier());
		landing.addProperty("escape_chance_on_miss", s.landingEscapeChance());
		root.add("landing", landing);
		JsonObject waiting = new JsonObject();
		waiting.addProperty("bite_base_chance_per_tick", s.biteBaseChancePerTick());
		waiting.addProperty("bait_off_chance", s.baitOffChance());
		root.add("waiting", waiting);
		JsonObject rods = new JsonObject();
		for (RodGear gear : defaults.values()) {
			JsonObject o = new JsonObject();
			o.addProperty("max_cast_distance", gear.maxCastDistance());
			o.addProperty("cast_accuracy", gear.castAccuracy());
			o.addProperty("max_line_tension", gear.maxLineTension());
			o.addProperty("reel_speed", gear.reelSpeed());
			o.addProperty("drag_strength", gear.dragStrength());
			rods.add(String.valueOf(gear.level()), o);
		}
		root.add("rods", rods);
		return new GsonBuilder().setPrettyPrinting().create().toJson(root);
	}

	private static JsonObject tierArray(final String key, final double[] values) {
		JsonObject obj = new JsonObject();
		JsonArray array = new JsonArray();
		for (double value : values) {
			array.add(value);
		}
		obj.add(key, array);
		return obj;
	}

	// Dipakai FishingLife agar tidak perlu impor List/Map di sana.
	public static List<Integer> gearLevels() {
		return List.copyOf(gears.keySet()).stream().sorted().toList();
	}
}
