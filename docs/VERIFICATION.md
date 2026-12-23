# Verifikasi JalanKita

Terakhir diperiksa: **23 Desember 2026**, pada versi 1.1.0, di macOS dengan Temurin JDK 17.

## Hasil pemeriksaan otomatis

| Pemeriksaan | Perintah | Hasil |
|---|---|---|
| Unit test | `./gradlew testDebugUnitTest` | Lulus: 56 tes, 0 gagal |
| Tes instrumentasi | `./gradlew connectedDebugAndroidTest` | Lulus: 11 tes, 0 gagal (10 `ReportDaoTest`, 1 `PhotoStorageTest`) di emulator Android 13 |
| Lint | `./gradlew lintDebug` | Lulus: 0 error, 41 peringatan, 2 petunjuk |
| APK debug | `./gradlew assembleDebug` | Berhasil |
| Policy Supabase | `bash supabase/tests/rls_test.sh` | Lulus di Postgres sekali pakai (Docker) |

Sebagian besar peringatan lint menyangkut versi dependensi atau plugin Gradle yang lebih baru. Sisanya mencakup resource yang tidak terpakai, target API, dan gaya kode.

## Pemeriksaan di emulator

Dijalankan dengan penyimpanan lokal di emulator Android 13 tanpa Google Play services, kecuali disebut lain:

- Mendaftar, keluar, lalu masuk lagi. Setelah keluar, tombol Kembali tidak membuka isi akun.
- Tombol Kembali dari Beranda menutup aplikasi (juga di Android 10).
- Lokasi terdeteksi lewat GPS sistem (juga di Android 10). Koordinat manual, termasuk dengan koma desimal, tetap dipakai setelah kembali ke formulir.
- Mengambil foto, membatalkan pratinjau, dan membatalkan pengambilan ulang. Foto pertama tetap ada dan foto yang tidak dipakai terhapus.
- Menyimpan laporan dalam mode pesawat. Setelah aplikasi ditutup paksa, laporan masih ada dengan status Menunggu Sinkronisasi.
- Mencari riwayat, membagikan laporan, membuka titik di peta lewat browser, dan menghapus laporan beserta foto dan notifikasinya.
- Tema terang, tema gelap, dan teks 150 persen pada Beranda, riwayat, dan detail laporan.

Di emulator Android 10, preview kamera muncul tetapi layanan kamera emulatornya berhenti saat foto diambil. Aplikasi menampilkan pesan setelah 15 detik. Kamera tiruan di Android 13 (`-camera-back emulated`) berfungsi.

## Belum diperiksa

- **Server Supabase sungguhan.** Aplikasi belum terhubung ke proyek Supabase, jadi pengiriman dan pemulihan laporan dari server baru diuji dengan tiruan. Tes policy memakai tiruan minimal skema `auth` dan `storage`, bukan Storage API.
- **Google Maps.** Belum diaktifkan.
- **Ponsel fisik dan perangkat dengan Google Play services.** Lokasi lewat Play services dan kamera sungguhan belum dicoba.
- **APK rilis.** Build rilis dan penandatanganan belum dicoba.

## Status screenshot

Ketiga gambar di `docs/screenshots/` diambil pada 23 Desember 2026 dari emulator Android 10 (1080 x 2400, 440 dpi), tanpa penyuntingan. Akunnya akun uji baru, sehingga semua hitungan laporan bernilai 0.

### Mengambil ulang

Jalankan dari akar repo. `JAVA_HOME` harus menunjuk ke JDK 17, dan hanya satu emulator yang boleh menyala.

1. Nyalakan emulator dari Device Manager di Android Studio (Android 10 atau lebih baru), tunggu sampai layar beranda muncul, lalu pasang aplikasi:

   ```bash
   export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"
   adb wait-for-device
   ./gradlew installDebug
   adb shell wm size 1080x2400
   adb shell am start -n org.umn.jalankita/.MainActivity
   ```

2. Di aplikasi, pilih **Daftar Akun Baru**. Buat beberapa laporan bila beranda ingin berisi data. Tema diatur di **Profil > Pengaturan > Tampilan**. Perintah `adb shell cmd uimode night yes` tidak berpengaruh di emulator Android 10.

3. Ambil gambar satu per satu. Sebelum setiap gambar, buka **Beranda** dan tunggu tampilan selesai berubah.

   ```bash
   # Pilih tema Terang di aplikasi, lalu buka Beranda
   adb shell settings put system font_scale 1.0
   adb exec-out screencap -p > docs/screenshots/home-light.png

   # Pilih tema Gelap di aplikasi, lalu buka Beranda
   adb exec-out screencap -p > docs/screenshots/home-dark.png

   # Teks 150 persen, tetap dengan tema Gelap
   adb shell settings put system font_scale 1.5
   adb exec-out screencap -p > docs/screenshots/home-large-font.png
   ```

4. Kembalikan pengaturan emulator, lalu buka ketiga gambar sebelum commit:

   ```bash
   adb shell settings put system font_scale 1.0
   adb shell wm size reset
   open docs/screenshots/*.png
   ```

Selagi emulator menyala, jalankan juga `./gradlew connectedDebugAndroidTest`. Lakukan setelah screenshot selesai karena aplikasi beserta datanya dapat terhapus dari emulator. Setelah itu, perbarui tanggal dan hasil di dokumen ini.
