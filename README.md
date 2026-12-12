# Fishing Life

Mod memancing orisinal untuk **Minecraft 26.2** (Fabric). Semua konten —
ikan, joran, koin, blok daur ulang, pedagang Fisherman, tekstur, model, dan
kode — dibuat sendiri untuk mod ini. **Tidak** memakai kode, model, tekstur,
suara, atau nama dari mod/addon pihak ketiga mana pun.

Ikon mod ini adalah nelayan pixel-art orisinal yang sedang memegang ikan
beserta jorannya.

## Fitur v0.3

- **Spot & bioma ikan**: lokasi memancing menentukan ikan — trout di sungai,
  clownfish di laut hangat, mudfish di rawa, icefish di daerah beku, tuna/
  kakap di laut, lele/sidat di rawa. Kualitas spot (Poor/Good/Great)
  memengaruhi peluang ikan langka, lebar zona timing, ukuran tangkapan,
  dan peluang shiny.
- **Ikan shiny (langka)**: setiap tangkapan punya peluang kecil menjadi
  shiny — ukuran lebih besar dan tercatat khusus di jurnal.
- **10 ikan mentah + 10 ikan matang**: sarden, bass, lele, kakap, tuna,
  sidat, trout, clownfish, mudfish, icefish — masuk loot mancing kustom
  (sarden paling umum, sidat paling langka), bisa dimasak di
  furnace/smoker/campfire.
- **4 joran bertier** (model 3D kustom, seperti joran vanilla):
  Regular Rod → Kings Blue Rod → Blue Dragon Rod → Golden Dragon Rod,
  makin tinggi tier makin besar bonus luck kail + gigitan lebih cepat.
- **Minigame memancing + timing bar**: tahan klik kanan untuk menarik ikan;
  marker timing bergerak bolak-balik — tahan saat marker berada di zona
  hijau untuk progres cepat & ketegangan rendah. Jaga progres sambil
  jangan sampai ketegangan senar meledak (senar putus).
- **Cuaca & waktu memengaruhi hasil**: hujan memberi ikan kecil ekstra
  (dan kadang koin tembaga, lebih sering saat badai); malam memberi lele/
  sidat ekstra (dan kadang koin perak). Sesuai kesulitan ikan.
- **Jurnal Ikan**: klik kanan item jurnal untuk membuka layar koleksi —
  jumlah tangkapan, rekor ukuran (cm), dan tangkapan shiny per ikan, total,
  dan quest aktif. Tersimpan permanen per pemain.
- **Quest Fisherman**: sneak + klik kanan Fisherman untuk terima quest
  "tangkap N ikan jenis tertentu"; setor dengan cara yang sama untuk
  hadiah koin sesuai kelangkaan ikan.
- **Umpan**: Cacing (dari dirt), Udang (sarden + prismarine), Emas
  (gold + string + glowstone dust). Taruh di tangan satunya joran —
  terpakai otomatis saat melempar: gigitan lebih cepat, luck lebih
  tinggi, dan minigame lebih mudah.
- **Rod Upgrade**: Rod Upgrade Kit (besi + string + koin emas) + joran =
  varian upgraded yang lebih awet dengan luck/lure lebih baik.
- **Loot mancing kustom**: tabel fish/junk/treasure sendiri — termasuk
  `plastic_scrap` sebagai sampah pancingan dan koin sebagai harta karun.
- **Koin** tembaga, perak, emas, berlian, zamrud (mata uang perdagangan).
- **Fisherman**: villager pedagang ikan yang muncul sendiri satu per dunia di
  siang hari dekat village & air. Beli hasil tangkapanmu dengan koin, atau
  beli joran/ikan matang darinya. Ada spawn egg-nya di creative tab.
- **Recycle Block**: klik kanan untuk menukar 9 plastic scrap → 1 koin
  tembaga, dengan pesan milestone jumlah daur ulang per pemain.

## Cara bermain singkat

1. Crafting **Regular Rod** (atau beli dari Fisherman) → mancing di air.
2. Ikan mentah bisa dimasak; sampah plastik didaur ulang di Recycle Block
   atau dijual ke Fisherman.
3. Kumpulkan koin untuk naik tier joran: Kings Blue (emas) → Blue Dragon →
   Golden Dragon.

## Requirement

- Minecraft **26.2**
- Fabric Loader ≥ 0.20.1 + Fabric API
- Java 25

Tidak ada dependensi mod lain.

## Build

```bash
./gradlew build
# jar hasil: build/libs/fishing-life-0.3.0.jar (+ sources jar)
```

Pasang jar ke folder `mods` seperti mod Fabric biasa.

## Roadmap (belum ada di v0.3)

- Ikan legendaris "boss" + event memancing khusus
- Turnamen memancing antar-pemain
- Akuarium untuk memajang ikan hasil tangkapan
- Geser kamera orang-pertama + animasi joran prosedural saat minigame
- Supply Crate dari loot treasure
- Menu konfigurasi (on/off minigame, laju progres/ketegangan)

## Kredit & lisensi

- Kode, model, dan tekstur Fishing Life: © 2026 Lemonty24, lisensi MIT
  (lihat `LICENSE`).
- Pengecualian atribusi: geometri disc koin tembaga/perak/emas didasarkan
  pada model referensi *"fantasy_designed_coins_-_gold_silver_copper"* oleh
  **Kigha**, dilisensikan di bawah **CC-BY-4.0**. Koin berlian & zamrud
  dibuat dengan pola yang sama.
- Minecraft adalah merek dagang Mojang/Microsoft; mod ini tidak berafiliasi.
