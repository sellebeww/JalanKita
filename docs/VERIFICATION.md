# Verifikasi JalanKita

Terakhir diperiksa: **23 Desember 2026**, pada kode commit `7bf965c`, di macOS dengan Temurin JDK 17.

## Hasil baseline

| Pemeriksaan | Perintah | Hasil |
|---|---|---|
| Unit test | `./gradlew testDebugUnitTest --rerun` | Lulus: 52 tes, 0 gagal, 0 error, 0 dilewati |
| Tes instrumentasi | `./gradlew connectedDebugAndroidTest` | Lulus: 10 tes, 0 gagal (9 `ReportDaoTest`, 1 `PhotoStorageTest`) di emulator Android 10 |
| Lint | `./gradlew lintAnalyzeDebug --rerun lintReportDebug --rerun lintDebug --rerun` | Lulus: 0 error, 40 peringatan, 2 petunjuk |
| APK debug | `./gradlew assembleDebug` | Berhasil |
| Tautan dokumentasi | Pemeriksaan tautan lokal di semua berkas Markdown | 22 tautan, 0 rusak |

Dari 40 peringatan lint, 27 menyangkut versi dependensi atau plugin Gradle yang lebih baru. Sisanya mencakup resource yang tidak terpakai, target API, dan gaya kode.

## Pemeriksaan di emulator

Alur berikut dijalankan pada emulator Android 10 dengan penyimpanan lokal:

- Konfirmasi password yang berbeda ditolak dengan pesan "Konfirmasi password tidak cocok".
- Pendaftaran akun baru berhasil dan membuka Beranda.
- Aplikasi dapat ditutup paksa lalu dibuka lagi dengan akun yang sama.
- Beranda tampil dalam tema terang, tema gelap, dan teks 150 persen.

**Diperbaiki.** Pendaftaran akun baru semula membuat aplikasi crash karena hitungan laporan bernilai `NULL` untuk akun tanpa laporan. `ReportDaoTest` kini mencakup kasus ini. Tesnya gagal sebelum perbaikan dan lulus sesudahnya.

**Belum diperbaiki.** Pada teks 150 persen di layar selebar 393 dp, label "Notifikasi" di navigasi bawah terpecah menjadi dua baris.

## Belum diperiksa

- **Policy Supabase, pemeriksaan ulang.** `bash supabase/tests/rls_test.sh` lulus pada pemeriksaan sebelumnya di tanggal yang sama (commit `7b751a1`), dan folder `supabase/` tidak berubah sejak itu. Tes tidak dapat diulang kali ini karena Docker tidak merespons.
- **Alur laporan.** Mengambil foto, memilih lokasi, dan menyimpan laporan belum dicoba lewat tampilan aplikasi.
- **Server Supabase sungguhan.** Aplikasi belum terhubung ke proyek Supabase. Tes policy memakai tiruan minimal skema `auth` dan `storage`, bukan Storage API.
- **Google Maps.** Belum diaktifkan.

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
