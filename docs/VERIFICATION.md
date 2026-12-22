# Verifikasi JalanKita

Terakhir diperiksa: **23 Desember 2026**, pada kode commit `7b751a1`, di macOS dengan Temurin JDK 17.

## Hasil baseline

| Pemeriksaan | Perintah | Hasil |
|---|---|---|
| Unit test | `./gradlew testDebugUnitTest --rerun` | Lulus: 52 tes, 0 gagal, 0 error, 0 dilewati |
| Lint | `./gradlew lintAnalyzeDebug --rerun lintReportDebug --rerun lintDebug --rerun` | Lulus: 0 error, 40 peringatan, 2 petunjuk |
| APK debug | `./gradlew assembleDebug` | Berhasil (task sudah mutakhir, memakai hasil build pada hari yang sama) |
| Policy Supabase | `bash supabase/tests/rls_test.sh` | Lulus di Postgres 16 lokal sekali pakai (Docker) |
| Tautan dokumentasi | Pemeriksaan tautan lokal di semua berkas Markdown | 22 tautan, 0 rusak |

Dari 40 peringatan lint, 27 menyangkut versi dependensi atau plugin Gradle yang lebih baru. Sisanya mencakup resource yang tidak terpakai, target API, dan gaya kode.

## Belum diperiksa

- **Tes instrumentasi.** 8 tes di `app/src/androidTest` (7 `ReportDaoTest`, 1 `PhotoStorageTest`) tidak dijalankan karena memerlukan emulator atau perangkat. Penghapusan metadata EXIF pada foto termasuk di sini.
- **Tampilan aplikasi.** Emulator tidak dijalankan karena ruang disk mesin pemeriksa hampir habis (sekitar 70 MB tersisa).
- **Server Supabase sungguhan.** Aplikasi belum terhubung ke proyek Supabase. Tes policy memakai tiruan minimal skema `auth` dan `storage`, bukan Storage API.
- **Google Maps.** Belum diaktifkan.

## Status screenshot

Ketiga gambar di `docs/screenshots/` adalah gambar lama yang masuk repo pada 29 September 2026, bukan hasil pemeriksaan hari ini. Isinya (6 laporan, 7 notifikasi) tidak muncul pada instalasi baru, karena aplikasi kini tidak membuat akun atau laporan contoh.

### Mengambil ulang

Langkah berikut belum dijalankan pada pemeriksaan ini. Siapkan ruang disk beberapa GB, lalu jalankan dari akar repo. `JAVA_HOME` harus menunjuk ke JDK 17, dan hanya satu emulator yang boleh menyala.

1. Nyalakan emulator dari Device Manager di Android Studio (Android 10 atau lebih baru), tunggu sampai layar beranda muncul, lalu pasang aplikasi:

   ```bash
   export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"
   adb wait-for-device
   ./gradlew installDebug
   adb shell wm size 1080x2400
   adb shell am start -n org.umn.jalankita/.MainActivity
   ```

2. Di aplikasi, pilih **Daftar Akun Baru**. Buat beberapa laporan bila beranda ingin berisi data. Biarkan tema pada **Ikuti Sistem**, lalu kembali ke **Beranda**.

3. Ambil gambar satu per satu. Setelah setiap perubahan tema atau ukuran teks, tunggu tampilan selesai berubah dan pastikan Beranda masih terbuka.

   ```bash
   # Terang
   adb shell cmd uimode night no
   adb shell settings put system font_scale 1.0
   adb exec-out screencap -p > docs/screenshots/home-light.png

   # Gelap
   adb shell cmd uimode night yes
   adb exec-out screencap -p > docs/screenshots/home-dark.png

   # Teks 150 persen (tema gelap, seperti gambar sebelumnya)
   adb shell settings put system font_scale 1.5
   adb exec-out screencap -p > docs/screenshots/home-large-font.png
   ```

4. Kembalikan pengaturan emulator, lalu buka ketiga gambar sebelum commit:

   ```bash
   adb shell settings put system font_scale 1.0
   adb shell cmd uimode night no
   adb shell wm size reset
   open docs/screenshots/*.png
   ```

Selagi emulator menyala, jalankan juga `./gradlew connectedDebugAndroidTest`. Lakukan setelah screenshot selesai karena aplikasi beserta datanya dapat terhapus dari emulator. Setelah itu, perbarui tanggal dan hasil di dokumen ini.
