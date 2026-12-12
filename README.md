# Fishing Life

Mod memancing orisinal untuk **Minecraft 26.2** (Fabric). Semua konten —
ikan, joran, koin, blok daur ulang, pedagang Fisherman, tekstur, model, dan
kode — dibuat sendiri untuk mod ini. **Tidak** memakai kode, model, tekstur,
suara, atau nama dari mod/addon pihak ketiga mana pun.

Ikon mod ini adalah nelayan pixel-art orisinal yang sedang memegang ikan
beserta jorannya.

## Rilisan v0.8 — perbaikan HUD sentuh, ikon ikan, senar & kartu hasil

- **HUD di tengah layar**: bar minigame (cast power/akurasi, tunggu/gigit,
  hook-set, stamina, tension, jarak, drag, status Calm/Run/Jump, prompt
  landing) sekarang muncul di tengah layar dengan ukuran lebih besar —
  sebelumnya di bawah layar sehingga tertutup kontrol overlay launcher
  sentuh. Bar timing lama (tidak dipakai server) dihapus.
- **Kartu hasil tangkap/gagal**: sukses menampilkan nama, tier, berat (kg),
  panjang (cm), kategori ukuran, harga, dan waktu fight (+ tanda rekor
  pribadi/shiny/legendaris); gagal menampilkan alasan jelas (hook-set
  meleset, senar putus, ikan kabur, landing gagal).
- **Kontrol sentuh penuh**: semua aksi jalan dengan tombol vanilla
  use/attack — tap use = lempar/hook-set/landing, tahan use = reel,
  tap attack saat fight = siklus preset drag. Landing tidak lagi wajib
  tombol X (tetap bisa: X atau tap use).
- **Ikon ikan diperbaiki**: 23 ikan raw tidak lagi kotak hitam (sebelumnya
  menunjuk tekstur placeholder hitam; kini memakai model 3D + tekstur asli
  per spesies) dan 46 ikan raw/cooked tidak lagi checkerboard ungu-hitam
  (UV model Blockbench 64px dinormalisasi ke ruang 0–16 dan geometri
  diskalakan ulang ke kotak 0–16 — sekaligus memperbaiki bentuk raksasa
  white wedge di tangan pertama untuk ikan besar).
- **Senar charged-cast**: lemparan R kini mengayunkan lengan (dulu tidak
  pernah swing sehingga senar tampak terlepas dari joran).
- **Keybind default baru**: reel alternatif = **C**, toggle animasi =
  **EQUAL** (sebelumnya keduanya kosong).
- **Debug**: `/fishinglife debug [player]` (permission gamemaster)
  menampilkan fase sesi, tension, stamina, jarak, drag, status ikan,
  sisa window hook-set/landing, dan id/tier/berat ikan di chat.

## Kontrol

| Aksi | Default (keyboard) | Sentuh / mouse |
|---|---|---|
| Lempar normal | Klik kanan (use) | Tap use |
| Charged cast (opsional) | Tahan **R**, lepas untuk melempar | — |
| Batal charged cast | Klik kanan saat charging | — |
| Hook-set | Tekan use sekali saat prompt "TARIK!" | Tap use |
| Reel selama fight | Tahan use | Tahan use |
| Reel alternatif | Tahan **C** | — |
| Drag | Mouse wheel saat fight | Tap **attack** (klik kiri) saat fight = siklus 25→50→75→100% |
| Landing | **X** atau tap use saat prompt landing | Tap use |
| Toggle animasi | **EQUAL** | — |

Semua keybind bisa diubah/di-unbind di Controls → Fishing Life. HUD hanya
muncul saat sesi minigame aktif (kail di air, tidak sneak).

## Rilisan v0.7 — 23 spesies ikan baru & mekanik Fishing Planet

- **Katalog ikan diganti total**: 36 spesies lama + legendaris umum diganti
  23 spesies bertingkat T1 (Pemula, kolam) sampai T6 (Legendaris, samudra
  terbuka), masing-masing dengan berat default, rentang kg, harga dasar,
  bobot spawn, lokasi, dan level joran minimum. Data bisa diubah di
  `config/fishing_life/fish.json` (dibuat otomatis saat pertama jalan).
- **Berat mengikuti ukuran ikan**: panjang ikan di-roll dari rentang
  ukuran spesies, lalu berat dihitung dari panjang itu (`w = (L/k)^3`),
  sehingga catatan terberat di jurnal selalu ikan yang benar-benar
  terbesar. Model 3D-nya pun diskalakan mengikuti panjang tipikal
  (pickerel mungil sampai paus biru raksasa); sumber Blockbench-nya ada
  di folder `blockbench/`.
- **Alur memancing baru**: tahan untuk mengisi meter lemparan (naik-turun)
  + kursor akurasi (klik kanan membatalkan), menunggu dengan aktivitas
  spot (bioma, kedalaman, fajar/senja, hujan, umpan) dan gigitan kecil
  (nibble) sebelum gigitan asli, jendela hook-set 0,6–0,25 detik per tier,
  lalu pertarungan dengan tension vs kekuatan senar joran, stamina ikan,
  jarak, drag (mouse wheel saat bertarung), dan perilaku Calm/Run/Jump.
  Akhiri dengan landing (tombol X; tier 5–6 wajib membawa Jaring Pendarat
  di inventaris). Semua nilai mekanik bisa diubah di
  `config/fishing_life/fishing.json`.
- **Item baru**: Jaring Pendarat (landing net) untuk mendaratkan ikan
  tier Sangat Sulit & Legendaris. Loot mancing vanilla kini hanya ikan
  vanilla; ikan kustom selalu dari tabel spesies sesuai joran + lokasi.

## Fitur v0.7

- **Animasi memancing third-person prosedural** (dihitung di Java, bukan
  aset dari mana pun): tahan charged-cast membuat karakter mengayun mundur
  mengisi kekuatan lalu mengayun melempar; saat menunggu joran bergoyang
  halus; ikan menggigit membuat joran menyentak (plus cipratan kecil);
  selama minigame lengan memompa mengikuti ritme reel dan bergetar saat
  tension tinggi; tangkapan berhasil dirayakan dengan joran terangkat,
  senar putus dengan animasi terkulai. Pemain lain di layar ikut teranimasi
  untuk fase lempar/tunggu/gigitan. Keybind opsional di Controls → Fishing
  Life: charged-cast (default R, tahan & lepas untuk lemparan lebih jauh),
  reel alternatif (default C), toggle animasi (default EQUAL).
  Klik kanan vanilla tetap melempar dan menahan klik kanan tetap reel —
  keybind tidak pernah memaksa/menggantikan kontrol vanilla.

## Fitur v0.6

- **Model ikan 3D anatomi realistis**: semua ikan (36 spesies + legendaris)
  kini dimodelkan sebagai badan 3D bersegmen yang meruncing (kepala–badan–
  ekor seperti ikan asli), lengkap dengan sirip ekor bercabang, sirip
  punggung/perut/dada, plat insang, garis lateral, dan mata menonjol di
  kedua sisi — plus ciri khas tiap spesies (pedang swordfish, umpan
  bercahaya anglerfish, kumis lele, duri lionfish, sirip panjang mahi-mahi,
  badan pipih flounder/stingray, mangkuk cumi gurita, cangkang kima, duri
  bulu babi, ekor melingkar kuda laut, dst.). Model matang memakai bentuk
  yang sama dengan palet warna keemasan. File sumber **Blockbench**
  (`.bbmodel`, format java_block, tekstur tertanam) tersedia di folder
  `blockbench/` dan bisa dibuka/diubah di Blockbench, lalu diekspor ulang
  bila ingin tweak manual.

## Fitur v0.5

- **26 spesies baru** (total 36 ikan mentah + 36 matang): port katalog ikan
  dari add-on Lemonty Fish (Bedrock) yang diimplementasikan ulang secara
  orisinal di Java — anchovy, barracuda, crab, flounder, giant clam, giant
  goldfish, golden trout, lionfish, mahi-mahi, pearl oyster, salmon king,
  sea bass, sea urchin, shad, striped bass, swordfish, yellowfin tuna,
  blobfish, anglerfish, koi, moray eel, oarfish, octopus, piranha, seahorse,
  stingray. Tiap spesies punya habitat bioma sendiri (swordfish/oarfish/
  anglerfish di laut dalam, lionfish/mahi di laut hangat, piranha di rawa,
  dst.), masuk loot mancing kustom, jurnal dua kolom, dan sebagian dibeli
  Fisherman dengan koin. Tekstur item digambar ulang dari skrip sendiri —
  tidak ada aset dari add-on aslinya yang disalin. Item kolaborasi
  (partner_fish) dan fauna raksasa ambient (paus/orca/hiu) add-on tersebut
  tidak diporting.

## Fitur v0.4

- **Ikan legendaris bos**: di spot Great (3%, khusus laut dalam dari
  perahu 5%) ada peluang ikan legendaris raksasa — minigame jauh lebih
  sulit, hadiah ikan legendaris + trofi + koin emas, dan tercatat khusus
  di jurnal.
- **Turnamen mancing**: sneak + klik kanan Fisherman sambil pegang joran
  untuk memulai turnamen 10 menit (siapa pun yang menangkap ikan ikut);
  poin dari jumlah/ukuran ikan, shiny +15, legendaris +100. Tiga besar
  dapat hadiah koin saat turnamen selesai.
- **Akuarium**: blok tangki kaca — klik kanan ikan mentah untuk melepasnya
  hidup di dalam tangki (maks 3), klik kanan tangan kosong untuk mengambil
  kembali.
- **Perahu & laut dalam**: mancing dari perahu di laut = spot Deep Sea —
  peluang treasure bawah laut (koin, prismarine, nautilus shell, sampai
  heart of the sea), ikan tuna/kakap/sidat besar lebih sering.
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
  jumlah tangkapan, rekor ukuran (cm), tangkapan shiny per ikan, tangkapan
  legendaris, total, dan quest aktif. Tersimpan permanen per pemain.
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
4. Cari spot Great untuk peluang shiny & ikan legendaris; pasang akuarium
   untuk memajang tangkapan terbaikmu, dan tantang teman di turnamen.

## Requirement

- Minecraft **26.2**
- Fabric Loader ≥ 0.20.1 + Fabric API
- Java 25

Tidak ada dependensi mod lain.

## Build

```bash
./gradlew build
# jar hasil: build/libs/fishing-life-0.8.1.jar (+ sources jar)
```

Pasang jar ke folder `mods` seperti mod Fabric biasa.

## Roadmap (belum ada di v0.4)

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
