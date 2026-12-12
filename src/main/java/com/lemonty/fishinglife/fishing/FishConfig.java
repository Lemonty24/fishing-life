package com.lemonty.fishinglife.fishing;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lemonty.fishinglife.FishingLife;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.RandomSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// Konfigurasi semua spesies ikan Fishing Life (STEP 3-4 & 8):
// tier, berat default/min/max (kg), harga dasar, bobot spawn, tipe lokasi,
// level joran minimum, dan konstanta panjang k (cm = k * kg^(1/3)).
// Nilai hardcoded di DEFAULTS adalah sumber kebenaran untuk registrasi item;
// file config/fishing_life/fish.json (dibuat otomatis saat pertama jalan)
// hanya menimpa angka-angka tersebut. Nilai hilang/invalid -> peringatan di
// log + default aman dipakai, tidak pernah crash.
//
// TODO art: model/tekstur ikan masih placeholder (fish_placeholder.png /
// cooked_fish_placeholder.png). Ganti dengan model .bbmodel asli per spesies
// dari folder blockbench/ proyek bila sudah diekspor ke resources.
public final class FishConfig {

	// Satu spesies ikan tangkapan kustom.
	public record SpeciesDef(String id, int tier, double defaultKg, double minKg, double maxKg,
			int basePrice, double spawnWeight, String location, int rodLevel, double lengthK) {
	}

	// Kategori ukuran dari fraksi berat terhadap berat maksimum spesies.
	public enum SizeCategory {
		SMALL(1.0f, "size.fishing_life.small"),
		MEDIUM(1.1f, "size.fishing_life.medium"),
		LARGE(1.25f, "size.fishing_life.large"),
		TROPHY(1.5f, "size.fishing_life.trophy");

		final float multiplier;
		final String langKey;

		SizeCategory(final float multiplier, final String langKey) {
			this.multiplier = multiplier;
			this.langKey = langKey;
		}

		public float multiplier() {
			return this.multiplier;
		}

		public String langKey() {
			return this.langKey;
		}
	}

	// Lokasi per tier (tag lokasi dipakai FishingSpot.locationTags):
	public static final String LOC_POND = "pond";
	public static final String LOC_LAKE_RIVER = "lake_river";
	public static final String LOC_BIG_RIVER_COAST = "big_river_coast";
	public static final String LOC_SHALLOW_SEA = "shallow_sea";
	public static final String LOC_DEEP_SEA = "deep_sea";
	public static final String LOC_OPEN_OCEAN = "open_ocean";

	// Urutan registry = urutan indeks jurnal/quest. Jangan ubah urutan ini
	// tanpa migrasi data tersimpan.
	public static final List<SpeciesDef> DEFAULTS = List.of(
			new SpeciesDef("redfin_pickerel", 1, 0.3, 0.2, 1, 5, 100, LOC_POND, 1, 44.8),
			new SpeciesDef("black_crappie", 1, 0.5, 0.3, 2.5, 8, 100, LOC_POND, 1, 44.1),
			new SpeciesDef("largemouth_bass", 1, 2, 1, 10, 12, 90, LOC_POND, 1, 35.7),
			new SpeciesDef("walleye", 2, 2, 1, 14, 20, 60, LOC_LAKE_RIVER, 5, 39.7),
			new SpeciesDef("northern_snakehead", 2, 3, 2, 10, 25, 60, LOC_LAKE_RIVER, 5, 41.6),
			new SpeciesDef("lake_trout", 2, 5, 3, 30, 35, 50, LOC_LAKE_RIVER, 5, 40.9),
			new SpeciesDef("atlantic_salmon", 2, 4, 3, 25, 40, 50, LOC_LAKE_RIVER, 5, 47.2),
			new SpeciesDef("african_tigerfish", 3, 2, 1, 5, 45, 35, LOC_BIG_RIVER_COAST, 10, 43.7),
			new SpeciesDef("skipjack_tuna", 3, 5, 2, 20, 40, 35, LOC_BIG_RIVER_COAST, 10, 40.9),
			new SpeciesDef("albacore_tuna", 3, 20, 15, 40, 80, 30, LOC_BIG_RIVER_COAST, 10, 40.5),
			new SpeciesDef("barracuda", 3, 10, 5, 40, 90, 30, LOC_BIG_RIVER_COAST, 10, 51.1),
			new SpeciesDef("nile_perch", 4, 40, 20, 200, 120, 15, LOC_SHALLOW_SEA, 18, 38.0),
			new SpeciesDef("blacktip_reef_shark", 4, 12, 10, 20, 150, 15, LOC_SHALLOW_SEA, 18, 56.7),
			new SpeciesDef("dogtooth_tuna", 4, 75, 50, 130, 200, 12, LOC_SHALLOW_SEA, 18, 37.9),
			new SpeciesDef("sturgeon", 4, 150, 50, 900, 300, 10, LOC_SHALLOW_SEA, 18, 47.0),
			new SpeciesDef("giant_grouper", 4, 150, 100, 400, 280, 10, LOC_SHALLOW_SEA, 18, 37.6),
			new SpeciesDef("swordfish", 5, 150, 100, 650, 450, 6, LOC_DEEP_SEA, 28, 56.5),
			new SpeciesDef("bluefin_tuna", 5, 200, 150, 680, 600, 5, LOC_DEEP_SEA, 28, 42.8),
			new SpeciesDef("blue_marlin", 5, 200, 150, 820, 650, 5, LOC_DEEP_SEA, 28, 51.3),
			new SpeciesDef("mola_mola", 5, 500, 200, 2300, 800, 4, LOC_DEEP_SEA, 28, 22.7),
			new SpeciesDef("great_white_shark", 6, 900, 700, 1900, 2000, 1, LOC_OPEN_OCEAN, 40, 46.7),
			new SpeciesDef("whale_shark", 6, 15000, 10000, 21000, 5000, 1, LOC_OPEN_OCEAN, 40, 30.0),
			new SpeciesDef("blue_whale", 6, 120000, 100000, 190000, 10000, 0.5, LOC_OPEN_OCEAN, 40, 41.0));

	private static volatile List<SpeciesDef> current = DEFAULTS;
	private static volatile Map<String, SpeciesDef> byId = index(DEFAULTS);

	private FishConfig() {
	}

	private static Map<String, SpeciesDef> index(final List<SpeciesDef> defs) {
		Map<String, SpeciesDef> map = new HashMap<>();
		for (SpeciesDef def : defs) {
			map.put(def.id(), def);
		}
		return map;
	}

	public static List<SpeciesDef> all() {
		return current;
	}

	public static SpeciesDef byId(final String id) {
		return id == null ? null : byId.get(id);
	}

	public static int indexOf(final String id) {
		if (id == null) {
			return -1;
		}
		for (int i = 0; i < current.size(); i++) {
			if (current.get(i).id().equals(id)) {
				return i;
			}
		}
		return -1;
	}

	public static String idAt(final int idx) {
		return idx >= 0 && idx < current.size() ? current.get(idx).id() : null;
	}

	// Muat config/fishing_life/fish.json bila ada; tulis file default bila
	// belum ada. Dipanggil sekali saat inisialisasi mod sebelum item dibuat.
	public static synchronized void load() {
		Path file;
		try {
			file = FabricLoader.getInstance().getConfigDir().resolve("fishing_life").resolve("fish.json");
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Fishing Life: tidak bisa membaca direktori config, memakai data ikan default", t);
			return;
		}
		try {
			if (!Files.exists(file)) {
				Files.createDirectories(file.getParent());
				Files.writeString(file, defaultJson(), StandardCharsets.UTF_8);
				FishingLife.LOGGER.info("Fishing Life: fish.json default ditulis ke {}", file);
				return;
			}
			String text = Files.readString(file, StandardCharsets.UTF_8);
			JsonObject root = JsonParser.parseString(text).getAsJsonObject();
			JsonArray arr = root.has("fish") && root.get("fish").isJsonArray() ? root.getAsJsonArray("fish") : null;
			if (arr == null) {
				FishingLife.LOGGER.warn("Fishing Life: fish.json tanpa array \"fish\", memakai default");
				return;
			}
			Map<String, SpeciesDef> merged = new HashMap<>(byId);
			for (JsonElement el : arr) {
				if (!el.isJsonObject()) {
					FishingLife.LOGGER.warn("Fishing Life: entri fish.json bukan objek, dilewati: {}", el);
					continue;
				}
				JsonObject obj = el.getAsJsonObject();
				String id = obj.has("id") ? obj.get("id").getAsString() : null;
				SpeciesDef fallback = DEFAULTS.stream().filter(d -> d.id().equals(id)).findFirst().orElse(null);
				if (fallback == null) {
					FishingLife.LOGGER.warn("Fishing Life: id ikan tak dikenal di fish.json, dilewati: {}", id);
					continue;
				}
				merged.put(id, sanitize(obj, fallback));
			}
			List<SpeciesDef> list = new ArrayList<>();
			for (SpeciesDef def : DEFAULTS) {
				list.add(merged.getOrDefault(def.id(), def));
			}
			current = List.copyOf(list);
			byId = index(current);
			FishingLife.LOGGER.info("Fishing Life: fish.json dimuat ({} spesies)", current.size());
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Fishing Life: gagal memuat fish.json, memakai data ikan default", t);
		}
	}

	private static SpeciesDef sanitize(final JsonObject obj, final SpeciesDef fb) {
		int tier = clampInt(readInt(obj, "tier", fb.tier(), fb), 1, 6);
		double minKg = readDouble(obj, "min_weight_kg", fb.minKg(), fb);
		double maxKg = readDouble(obj, "max_weight_kg", fb.maxKg(), fb);
		if (!(minKg > 0) || Double.isNaN(minKg)) {
			FishingLife.LOGGER.warn("Fishing Life: min_weight_kg {} tidak valid untuk {}, memakai default {}", minKg, fb.id(), fb.minKg());
			minKg = fb.minKg();
		}
		if (!(maxKg >= minKg) || Double.isNaN(maxKg)) {
			FishingLife.LOGGER.warn("Fishing Life: max_weight_kg {} < min untuk {}, memakai default {}", maxKg, fb.id(), fb.maxKg());
			maxKg = Math.max(fb.maxKg(), minKg);
		}
		double defKg = readDouble(obj, "default_weight_kg", fb.defaultKg(), fb);
		if (!(defKg > 0) || Double.isNaN(defKg)) {
			defKg = fb.defaultKg();
		}
		defKg = Math.max(minKg, Math.min(maxKg, defKg));
		int price = Math.max(0, readInt(obj, "base_price", fb.basePrice(), fb));
		double spawn = readDouble(obj, "spawn_weight", fb.spawnWeight(), fb);
		if (!(spawn > 0) || Double.isNaN(spawn)) {
			FishingLife.LOGGER.warn("Fishing Life: spawn_weight {} tidak valid untuk {}, memakai default {}", spawn, fb.id(), fb.spawnWeight());
			spawn = fb.spawnWeight();
		}
		String location = obj.has("location") && obj.get("location").isJsonPrimitive()
				? obj.get("location").getAsString() : fb.location();
		if (location == null || location.isBlank()) {
			location = fb.location();
		}
		int rod = Math.max(1, readInt(obj, "rod_level", fb.rodLevel(), fb));
		double k = readDouble(obj, "length_k", fb.lengthK(), fb);
		if (!(k > 0) || Double.isNaN(k)) {
			k = fb.lengthK();
		}
		return new SpeciesDef(fb.id(), tier, defKg, minKg, maxKg, price, spawn, location, rod, k);
	}

	private static int clampInt(final int v, final int lo, final int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static int readInt(final JsonObject obj, final String key, final int fallback, final SpeciesDef fb) {
		if (!obj.has(key)) {
			FishingLife.LOGGER.warn("Fishing Life: {} tanpa \"{}\", memakai default {}", fb.id(), key, fallback);
			return fallback;
		}
		try {
			return obj.get(key).getAsInt();
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Fishing Life: \"{}\" {} tidak valid, memakai default {}", key, fb.id(), fallback);
			return fallback;
		}
	}

	private static double readDouble(final JsonObject obj, final String key, final double fallback, final SpeciesDef fb) {
		if (!obj.has(key)) {
			FishingLife.LOGGER.warn("Fishing Life: {} tanpa \"{}\", memakai default {}", fb.id(), key, fallback);
			return fallback;
		}
		try {
			return obj.get(key).getAsDouble();
		} catch (Throwable t) {
			FishingLife.LOGGER.warn("Fishing Life: \"{}\" {} tidak valid, memakai default {}", key, fb.id(), fallback);
			return fallback;
		}
	}

	private static String defaultJson() {
		JsonObject root = new JsonObject();
		root.addProperty("_comment", "TODO art: tekstur/model ikan masih placeholder fish_placeholder.png. "
				+ "Data per ikan: tier 1-6, default/min/max_weight_kg, base_price, spawn_weight, "
				+ "location (pond/lake_river/big_river_coast/shallow_sea/deep_sea/open_ocean), "
				+ "rod_level minimum, length_k (cm = k * kg^(1/3)). Nilai hilang/invalid -> default + peringatan log.");
		JsonArray arr = new JsonArray();
		for (SpeciesDef d : DEFAULTS) {
			JsonObject o = new JsonObject();
			o.addProperty("id", d.id());
			o.addProperty("tier", d.tier());
			o.addProperty("default_weight_kg", d.defaultKg());
			o.addProperty("min_weight_kg", d.minKg());
			o.addProperty("max_weight_kg", d.maxKg());
			o.addProperty("base_price", d.basePrice());
			o.addProperty("spawn_weight", d.spawnWeight());
			o.addProperty("location", d.location());
			o.addProperty("rod_level", d.rodLevel());
			o.addProperty("length_k", d.lengthK());
			arr.add(o);
		}
		root.add("fish", arr);
		return new GsonBuilder().setPrettyPrinting().create().toJson(root);
	}

	// Berat tangkapan: ratio = random()^2 (condong ke kecil), lalu
	// min + (max-min) * ratio, di-clamp ke max.
	public static double rollWeight(final SpeciesDef def, final RandomSource random) {
		float ratio = random.nextFloat();
		ratio *= ratio;
		double w = def.minKg() + (def.maxKg() - def.minKg()) * ratio;
		return Math.max(def.minKg(), Math.min(def.maxKg(), w));
	}

	// Panjang minimum/maksimum spesies (cm) dari batas beratnya.
	public static double minLengthCm(final SpeciesDef def) {
		return def.lengthK() * Math.cbrt(def.minKg());
	}

	public static double maxLengthCm(final SpeciesDef def) {
		return def.lengthK() * Math.cbrt(def.maxKg());
	}

	// Panjang tipikal (cm) pada berat default — acuan skala model fisik.
	public static double typicalLengthCm(final SpeciesDef def) {
		return def.lengthK() * Math.cbrt(def.defaultKg());
	}

	// Roll UKURAN ikan lebih dulu: panjang di antara batas spesies dengan
	// ratio = random()^2 (condong ke kecil). Berat kemudian SELALU
	// diturunkan dari panjang ini (lihat weightFromLengthCm), jadi berat
	// mengikuti ukuran ikan sungguhan — bukan angka tulisan yang berdiri
	// sendiri. Pengali spot/shiny diterapkan ke panjang, lalu berat
	// dihitung ulang dari panjang final.
	public static int rollLengthCm(final SpeciesDef def, final RandomSource random) {
		float ratio = random.nextFloat();
		ratio *= ratio;
		double len = minLengthCm(def) + (maxLengthCm(def) - minLengthCm(def)) * ratio;
		return Math.max(1, (int) Math.round(len));
	}

	// Berat (kg) dari panjang (cm): inversi lengthCm, w = (L/k)^3.
	// Panjang final di atas maksimum spesies (mis. shiny/spot besar)
	// menghasilkan berat di atas maxKg secara proporsional — memang
	// mengikuti ukuran. Batas bawah tetap minKg spesies.
	public static double weightFromLengthCm(final SpeciesDef def, final double lengthCm) {
		double w = Math.pow(Math.max(0.0, lengthCm) / Math.max(0.001, def.lengthK()), 3.0);
		return Math.max(def.minKg(), w);
	}

	// Kategori ukuran dari panjang terhadap panjang maksimum spesies.
	public static SizeCategory sizeCategoryFromLength(final SpeciesDef def, final double lengthCm) {
		double frac = maxLengthCm(def) > 0 ? lengthCm / maxLengthCm(def) : 0;
		if (frac < 0.25) {
			return SizeCategory.SMALL;
		}
		if (frac < 0.75) {
			return SizeCategory.MEDIUM;
		}
		if (frac <= 0.95) {
			return SizeCategory.LARGE;
		}
		return SizeCategory.TROPHY;
	}

	// Faktor skala model fisik per spesies: akar pangkat tiga dari rasio
	// panjang tipikal terhadap bass acuan 45 cm, di-clamp 0.55-3.2. Grid
	// model Java memang 16 satuan, jadi skala linear asli mustahil
	// (paus biru 2000 cm vs pickerel 30 cm); akar pangkat tiga dipakai
	// karena keterkaitan berat-panjang itu sendiri kubik.
	public static double modelScale(final SpeciesDef def) {
		double s = Math.cbrt(typicalLengthCm(def) / 45.0);
		return Math.max(0.55, Math.min(3.2, s));
	}

	// Kategori ukuran dari fraksi berat/max: Small <25%, Medium 25-75%,
	// Large 75-95%, Trophy >95%.
	public static SizeCategory sizeCategory(final SpeciesDef def, final double weightKg) {
		double frac = def.maxKg() > 0 ? weightKg / def.maxKg() : 0;
		if (frac < 0.25) {
			return SizeCategory.SMALL;
		}
		if (frac < 0.75) {
			return SizeCategory.MEDIUM;
		}
		if (frac <= 0.95) {
			return SizeCategory.LARGE;
		}
		return SizeCategory.TROPHY;
	}

	// Harga jual: base * (weight/default) * pengali ukuran, rasio berat
	// di-cap 10x, dibulatkan ke int.
	public static int price(final SpeciesDef def, final double weightKg, final SizeCategory category) {
		if (def.basePrice() <= 0) {
			return 0;
		}
		double ratio = Math.min(10.0, weightKg / Math.max(0.001, def.defaultKg()));
		long p = Math.round(def.basePrice() * ratio * category.multiplier());
		return (int) Math.max(1, Math.min(Integer.MAX_VALUE, p));
	}

	public static int price(final SpeciesDef def, final double weightKg) {
		return price(def, weightKg, sizeCategory(def, weightKg));
	}

	// Panjang (cm) dari berat: k * weight^(1/3), minimum 1.
	public static int lengthCm(final SpeciesDef def, final double weightKg) {
		double len = def.lengthK() * Math.cbrt(Math.max(0.0, weightKg));
		return Math.max(1, (int) Math.round(len));
	}

	// Format berat kg untuk pesan/jurnal: <10 kg dua desimal, <100 satu
	// desimal, sisanya bilangan bulat (pemisah ribuan siap i18n seadanya).
	public static String formatWeight(final double kg) {
		if (kg < 10) {
			return String.format(Locale.ROOT, "%.2f", kg);
		}
		if (kg < 100) {
			return String.format(Locale.ROOT, "%.1f", kg);
		}
		return String.format(Locale.ROOT, "%,.0f", kg);
	}

	// Pilih spesies tertimbang spawn_weight di antara yang rodLevel-nya
	// terpenuhi dan lokasinya termasuk tags spot. Fallback berjenjang agar
	// tangkapan tidak pernah kosong: rod-eligible lokasi mana pun, lalu
	// spesies tier 1 tertimbang.
	public static SpeciesDef pick(final RandomSource random, final int rodLevel, final Set<String> locations) {
		List<SpeciesDef> pool = new ArrayList<>();
		for (SpeciesDef d : current) {
			if (d.rodLevel() <= rodLevel && (locations == null || locations.isEmpty() || locations.contains(d.location()))) {
				pool.add(d);
			}
		}
		if (pool.isEmpty()) {
			for (SpeciesDef d : current) {
				if (d.rodLevel() <= rodLevel) {
					pool.add(d);
				}
			}
		}
		if (pool.isEmpty()) {
			for (SpeciesDef d : current) {
				if (d.tier() == 1) {
					pool.add(d);
				}
			}
		}
		if (pool.isEmpty()) {
			pool = current;
		}
		return weighted(random, pool);
	}

	public static SpeciesDef pickTier(final RandomSource random, final int tier) {
		List<SpeciesDef> pool = new ArrayList<>();
		for (SpeciesDef d : current) {
			if (d.tier() == tier) {
				pool.add(d);
			}
		}
		if (pool.isEmpty()) {
			pool = current;
		}
		return weighted(random, pool);
	}

	private static SpeciesDef weighted(final RandomSource random, final List<SpeciesDef> pool) {
		double total = 0;
		for (SpeciesDef d : pool) {
			total += Math.max(0.0, d.spawnWeight());
		}
		if (!(total > 0)) {
			return pool.get(0);
		}
		double roll = random.nextFloat() * total;
		for (SpeciesDef d : pool) {
			roll -= Math.max(0.0, d.spawnWeight());
			if (roll < 0) {
				return d;
			}
		}
		return pool.get(pool.size() - 1);
	}
}
