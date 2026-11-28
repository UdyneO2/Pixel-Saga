# Menyiapkan cloud save dan papan skor

Tanpa langkah ini game tetap jalan penuh sebagai tamu. Semua langkah di bawah gratis.

## 1. Google Sheet dan Apps Script
1. Buat Google Sheet baru, misalnya "Pixel Saga Cloud".
2. Buka Extensions > Apps Script, hapus isi bawaan, lalu tempel isi `apps-script/Code.gs`.
3. Biarkan `CLIENT_ID` dulu. Kamu mengisinya di langkah 3.

## 2. OAuth client di Google Cloud Console
1. Buka console.cloud.google.com, pilih atau buat project.
2. APIs & Services > OAuth consent screen: isi nama aplikasi dan email, tambahkan akun kamu sebagai test user.
3. Credentials > Create credentials > OAuth client ID, buat **dua** client:
   - Tipe **Web application**. Salin client ID-nya. Ini yang dipakai di `PS_WEB_CLIENT_ID` dan `CLIENT_ID` Apps Script.
   - Tipe **Android**, package `com.udyneos.pixelsaga`, dengan SHA-1 keystore yang menandatangani APK. Untuk APK debug dari CI, ambil SHA-1 dari keystore debug yang dipakai runner, atau pakai keystore rilis sendiri (lihat langkah 5) supaya SHA-1 tetap.

## 3. Deploy Apps Script
1. Isi `CLIENT_ID` di `Code.gs` dengan client ID tipe Web tadi.
2. Deploy > New deployment > Web app. Execute as: Me. Who has access: Anyone.
3. Salin URL web app yang berakhiran `/exec`. Ini nilai `PS_SCRIPT_URL`.
4. Setelah mengubah kode, buat deployment baru atau pilih "Manage deployments" lalu versi baru, supaya URL yang sama memakai kode terbaru.

## 4. Menyambungkan ke build
Di repo GitHub: Settings > Secrets and variables > Actions, tambahkan:
- `PS_WEB_CLIENT_ID`: client ID tipe Web
- `PS_SCRIPT_URL`: URL `/exec`

Build lokal di Android Studio: set kedua variabel itu di environment sebelum membuka proyek.

## 5. Tanda tangan rilis (opsional tapi disarankan)
Buat keystore sekali, lalu simpan di secrets:
```
keytool -genkeypair -v -keystore release.jks -alias pixelsaga -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks
```
Secrets: `PS_KEYSTORE_BASE64` (hasil base64), `PS_KEYSTORE_PASSWORD`, `PS_KEY_ALIAS`, `PS_KEY_PASSWORD`. Tanpa secrets ini, APK release memakai kunci debug.
Daftarkan SHA-1 keystore ini di client Android pada langkah 2.

## Cara kerjanya
- Login lewat Credential Manager menghasilkan ID token Google. Apps Script memeriksanya ke `oauth2.googleapis.com/tokeninfo` dan mencocokkan audience dengan `CLIENT_ID`.
- Save disimpan per akun di sheet `saves`. Skor dihitung ulang di server dari isi save: level x 100 + boss x 1000 + langkah misi x 50.
- Saat login, progres yang skornya lebih tinggi menang, entah lokal atau cloud. Unggahan berjalan tiap dua menit, saat keluar ke judul, dan saat login, selama token masih berlaku (sekitar satu jam). Setelah itu login ulang dari layar judul.
- Papan skor menampilkan 20 teratas dan bisa dilihat tanpa login.
- Pemain bisa memalsukan isi save yang dikirim dari APK yang dimodifikasi. Verifikasi token hanya memastikan akunnya asli, bukan progresnya jujur. Untuk game santai ini cukup.

## Aset audio CC0
Taruh berkas di `app/src/main/assets/audio/`: `swing.ogg`, `hit.ogg`, `hurt.ogg`, `gold.ogg`, `levelup.ogg`, `skill.ogg`, dan `music.ogg` untuk musik latar. Berkas yang ada menimpa suara buatan kode. Catat sumber dan lisensinya di `ASSETS_LICENSES.md`.
