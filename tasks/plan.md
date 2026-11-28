# Rencana implementasi: Pixel Saga

Spesifikasi: hasil sesi grilling (27 Nov 2026), ringkasan ada di ROADMAP.md.

## Gambaran umum
Action RPG real-time 2D pixel art untuk Android, package `com.udyneos.pixelsaga`. Full Kotlin, Jetpack Compose untuk UI dan `Canvas` untuk dunia game. Dunia open world prosedural per chunk dari seed, kontrol sentuh (joystick kiri, tombol serang/dash/skill kanan), layar landscape terkunci, minSdk 26. Leaderboard dan cloud save lewat login Google dan Apps Script + Google Sheets, tamu tetap bisa main offline.

## Keputusan arsitektur
- Game loop memakai `withFrameNanos` di Compose. Logika di `GameEngine`, gambar di `Renderer` lewat `nativeCanvas`, supaya ribuan tile per detik tidak lewat rekomposisi.
- Dunia dihasilkan dari seed lewat value noise. Kota di sekitar (0,0) selalu sama, wilayah liar berbeda tiap seed. Chunk 16x16 tile di-cache dan dibuang saat jauh.
- Semua gambar lewat `SpriteStore`. Ia mencari PNG di `assets/sprites/` lebih dulu (aset CC0), lalu memakai sprite sementara yang digambar lewat kode. Mengganti aset tidak menyentuh logika.
- Kustomisasi karakter memakai lapisan: badan, rambut, baju. Tiap lapisan punya gaya dan warna.
- String UI di `strings.xml` (Indonesia). Teks yang dibaca pemain ditulis tanpa gaya template.
- Fitur per phase dikunci di `FeatureFlags.kt`.

## Daftar task

### Phase 1: Inti
- [x] T1: Kerangka proyek Gradle + CI GitHub Actions
- [x] T2: Generator dunia prosedural per chunk
- [x] T3: Sprite store dan sprite sementara
- [x] T4: Game loop, kamera, renderer
- [x] T5: Kontrol sentuh (joystick, serang, dash, skill)
- [x] T6: Combat dasar: musuh slime, damage, knockback, respawn
- [x] T7: Kustomisasi karakter dan penyimpanan lokal

### Checkpoint: Inti
- [ ] CI membangun debug APK tanpa error (belum diverifikasi, build pertama di GitHub Actions)
- [ ] Pemain bisa membuat karakter, berjalan di kota, keluar ke wilayah liar, melawan slime, dan respawn saat kalah

### Phase 2: Progres
- [x] T8: Level, XP, stat
- [x] T9: Equipment dan inventori
- [x] T10: Skill tree dan 12 skill
- [x] T11: Empat biome dan 10 jenis musuh
- [x] T12: Empat boss
- [x] T13: NPC, dialog, main quest, side quest
- [x] T14: Save lokal lengkap

### Checkpoint: Progres
- [ ] Main quest bisa ditamatkan dari awal sampai boss terakhir

### Phase 3: Cloud + Polish
- [x] T15: Login Google (Credential Manager) + mode tamu
- [x] T16: Apps Script: verifikasi token, simpan save, leaderboard
- [x] T17: Layar leaderboard dan sinkronisasi save
- [x] T18: Audio CC0 (SFX dan musik)
- [x] T19: Optimasi, pengaturan, release APK

### Checkpoint: Selesai
- [ ] Semua kriteria penerimaan terpenuhi, siap rilis

## Risiko
| Risiko | Dampak | Mitigasi |
|---|---|---|
| Aset CC0 berlapis untuk kustomisasi terbatas | Sedang | `SpriteStore` mendukung PNG per lapisan; pilihan v1 mengikuti pack yang tersedia |
| Performa Canvas di HP lama | Sedang | Gambar tile lewat bitmap cache, chunk dibuang saat jauh, ukur FPS di Phase 3 |
| Verifikasi ID token di Apps Script | Sedang | Pakai endpoint tokeninfo Google, simpan hanya `sub` dan nama tampilan |
| Build tidak bisa dites di workspace (tanpa Android SDK) | Tinggi | Semua build lewat GitHub Actions, periksa log tiap tag |

## Pertanyaan terbuka
- Pack aset CC0 mana yang dipakai untuk karakter berlapis (perlu dipilih saat aset diunduh dari komputer kamu).
