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

## Phase 3: Cloud + Polish
Lihat `plan.md`, T15 sampai T19.
