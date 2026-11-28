# Daftar task Pixel Saga

## Phase 1: Inti

- [ ] **T1 Kerangka proyek + CI.** Kriteria: `gradle assembleDebug` jalan di CI; tag `v*` menghasilkan debug dan release APK. Verifikasi: log GitHub Actions hijau. Skala: M.
- [ ] **T2 Dunia prosedural.** Kriteria: seed sama menghasilkan dunia sama; kota tetap di sekitar (0,0); air, pasir, hutan, padang, gurun muncul. Skala: M.
- [ ] **T3 Sprite store.** Kriteria: tile, slime, dan karakter tergambar; PNG di `assets/sprites/` menimpa sprite sementara. Skala: M.
- [ ] **T4 Game loop dan renderer.** Kriteria: kamera mengikuti pemain, hanya tile terlihat yang digambar, delta waktu dibatasi. Skala: M.
- [ ] **T5 Kontrol sentuh.** Kriteria: joystick dan tiga tombol bisa dipakai bersamaan (multi-touch). Skala: S.
- [ ] **T6 Combat dasar.** Kriteria: serang melukai slime di depan, dash kebal singkat, skill Nova punya cooldown, kalah berarti respawn di kota dan kehilangan 20% emas. Skala: M.
- [ ] **T7 Kustomisasi karakter.** Kriteria: pilih kulit, rambut, baju, warna; hasil tersimpan dan dimuat ulang. Skala: M.

### Checkpoint Phase 1
- [ ] Debug APK terpasang dan bisa dimainkan dari layar judul sampai kalah dan respawn
- [ ] Tinjauan oleh pemilik proyek sebelum Phase 2

## Phase 2: Progres
Lihat `plan.md`, T8 sampai T14.


## Phase 2: Progres (kode selesai, belum diuji di perangkat)

- [x] **T8 Level, XP, stat.** Level maksimal 20, 1 poin skill per level, nyawa dan serangan naik per level.
- [x] **T9 Equipment dan inventori.** 5 senjata dan 5 zirah, jatuh dari musuh, hadiah boss dan quest, atau dibeli di toko Sari.
- [x] **T10 Skill tree.** 6 skill aktif (Nova, Tebasan Lebar, Panah Api, Penyembuh, Perisai, Gempa) dan 6 pasif, dengan syarat prasyarat.
- [x] **T11 Biome dan musuh.** Padang, hutan, gurun, salju; 10 jenis musuh yang menyesuaikan biome dan makin kuat makin jauh dari desa.
- [x] **T12 Boss.** 4 boss, masing-masing di biome sendiri, dengan serbuan bertelegraf dan memanggil anak buah di bawah separuh nyawa.
- [x] **T13 NPC, dialog, quest.** Tetua Arga (misi utama 9 langkah), Bayu, Sari (toko), Tabib Laras (pemulihan), tiga misi sampingan.
- [x] **T14 Save lokal.** Seluruh progres disimpan sebagai JSON tiap 15 detik, saat aplikasi masuk latar belakang, dan saat keluar.

### Checkpoint Phase 2
- [ ] CI membangun APK tanpa error
- [ ] Misi utama bisa ditamatkan dari Tetua sampai Raja Es
- [ ] Tinjauan oleh pemilik proyek sebelum Phase 3

## Phase 3: Cloud + Polish (kode selesai, belum diuji di perangkat)

- [x] **T15 Login Google.** Credential Manager, mode tamu tetap penuh bila cloud belum disiapkan.
- [x] **T16 Apps Script.** `apps-script/Code.gs`: verifikasi token, simpan save per akun, skor dihitung di server, 20 teratas.
- [x] **T17 Papan skor dan sinkron save.** Progres yang lebih tinggi menang saat login; unggah tiap 2 menit, saat keluar, saat login.
- [x] **T18 Audio.** Efek suara dibuat lewat kode, bisa ditimpa berkas CC0 di `assets/audio/`; musik bila `music.ogg` ada; tombol nyala/mati di menu.
- [x] **T19 Rilis.** Penandatanganan release lewat secrets CI, variabel build untuk client ID dan URL, `SETUP_CLOUD.md`.

### Checkpoint Phase 3
- [ ] CI membangun APK tanpa error
- [ ] Login Google, sinkron save, dan papan skor dites dengan akun nyata
- [ ] Keseimbangan angka dites dan disesuaikan
