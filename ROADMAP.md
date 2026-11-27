# Pixel Saga

Action RPG real-time 2D pixel art untuk Android. Package `com.udyneos.pixelsaga`, full Kotlin, Jetpack Compose + Canvas, landscape, minSdk 26.

## Keputusan desain
- Fantasi klasik, open world prosedural per chunk dari seed, kota tetap di tengah
- Joystick kiri; serang, dash, skill di kanan
- Kustomisasi karakter penuh: kulit, rambut, baju, warna
- Main quest linear dengan side quest dari NPC
- Kalah berarti respawn di desa dan kehilangan sebagian emas
- Konten v1: 4 biome, 4 boss, 10 musuh, 12 skill
- Aset gambar dan audio dari sumber CC0 (Kenney, OpenGameArt), lisensi dicatat di `ASSETS_LICENSES.md`
- Login Google dengan mode tamu offline; leaderboard dan cloud save lewat Apps Script + Google Sheets
- Teks dalam game berbahasa Indonesia, string di `strings.xml`

## Phase
1. Inti (selesai di versi ini): proyek, dunia prosedural, kontrol, combat dasar, kustomisasi karakter, CI
2. Progres: level, equipment, skill tree, biome, musuh, boss, NPC, quest
3. Cloud + Polish: login Google, leaderboard, cloud save, audio, optimasi

Rincian task ada di `tasks/plan.md` dan `tasks/todo.md`.

## Build
Push tag `v*` (misalnya `v0.1.0`) dan GitHub Actions membuat `PixelSaga-debug.apk` dan `PixelSaga-release.apk`. Workflow juga bisa dijalankan manual.

## Mengganti sprite sementara
Taruh PNG 16x16 di `app/src/main/assets/sprites/` dengan nama `tile_grass_0.png`, `tile_tree_2.png`, `slime_0.png`, dan seterusnya. Jenis tile: grass, dark_grass, sand, path, water, tree, rock, wall. Berkas yang ada menimpa sprite sementara tanpa perubahan kode.
