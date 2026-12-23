# Privasi JalanKita

Dokumen ini menjelaskan data yang diproses aplikasi berdasarkan kode saat ini. Backend belum terhubung ke proyek Supabase; bagian server menjelaskan perilaku setelah [skema](../supabase/schema.sql) dipasang. Ini dokumentasi teknis, belum kebijakan privasi resmi untuk publik.

## Data yang diproses

| Data | Kegunaan | Di perangkat | Di server (jika Supabase aktif) |
|---|---|---|---|
| Nama dan email | Akun dan nama pelapor | Ya | Ya, tabel `profiles` dan Supabase Auth |
| Password | Masuk | Akun lokal: hash SHA-256 dengan salt. Akun Supabase: tidak disimpan aplikasi | Dikelola Supabase Auth |
| Foto kerusakan | Bukti laporan | Ya, direktori privat aplikasi | Ya, bucket privat `report-images` |
| Koordinat dan nama jalan | Menunjukkan letak kerusakan | Ya | Ya, tabel `reports` |
| Kategori, deskripsi, waktu, status | Isi dan tindak lanjut laporan | Ya | Ya, tabel `reports` |
| Notifikasi | Kabar pengiriman dan status | Ya | Ya, tabel `notifications` |

Aplikasi tidak memasang SDK iklan atau analitik.

## Foto

- Foto diambil lewat kamera di dalam aplikasi, lalu dikodekan ulang menjadi JPEG dengan sisi terpanjang 1280 piksel. Proses ini membuang EXIF, termasuk koordinat GPS dan model perangkat. Hanya hasil ini yang disimpan dan diunggah.
- Isi gambar tidak disamarkan. Wajah, pelat nomor, atau rumah yang ikut terfoto tetap terlihat. Arahkan kamera ke kerusakan jalan saja.
- Di server, foto hanya dapat dibaca pemilik akun dan pengelola proyek Supabase.

## Lokasi

- Koordinat laporan disimpan dengan presisi penuh karena petugas perlu menemukan titik kerusakannya. Koordinat ini bisa menunjukkan tempat pelapor berada, jadi baris laporan hanya dapat dibaca pemiliknya dan pengelola proyek.
- Lokasi bisa dipilih manual tanpa memberi izin GPS.
- Peringatan sekitar membaca lokasi hanya selama layar yang memakainya terbuka. Posisi itu tidak disimpan dan tidak dikirim ke server JalanKita. Tidak ada pelacakan di latar belakang.

## Pihak lain yang menerima data

- **Supabase**, jika dikonfigurasi: akun, laporan, dan foto.
- **Layanan geocoder Android** di perangkat: koordinat, untuk mencari nama jalan.
- **Google Play Services**: penyedia lokasi perangkat. Tanpa layanan ini, aplikasi memakai GPS sistem.
- **Aplikasi yang Anda pilih** lewat tombol Bagikan atau Buka di Aplikasi Peta: kategori, koordinat, dan keterangan laporan. Nama pelapor dan foto tidak disertakan.
- **Google Maps**, hanya jika API key diisi: area peta yang dibuka.
- **Pencadangan Android**: `allowBackup` masih aktif tanpa pengecualian. Jika pencadangan aktif di perangkat, data aplikasi termasuk foto, koordinat, dan akun lokal dapat ikut tersalin ke akun Google pengguna.

## Menghapus data

- Menghapus data aplikasi atau mencopot aplikasi menghilangkan data di perangkat itu, tetapi bukan salinan di server atau cadangan Android.
- Keluar dari akun tidak menghapus laporan di perangkat. Pada perangkat yang dipakai bersama, peta akun berikutnya masih menampilkan laporan yang tersimpan.
- Laporan yang belum terkirim dapat dihapus lewat **Detail Laporan > Hapus Laporan**, termasuk fotonya di perangkat.
- Aplikasi belum dapat menghapus laporan yang sudah terkirim atau akun. Penghapusan di server dilakukan pengelola proyek: menghapus pengguna ikut menghapus profil, laporan, dan notifikasinya, sedangkan foto di `report-images/{user_id}/` harus dihapus terpisah.
- Masa simpan data di server belum ditentukan.

Kontrol akses dan sisa risikonya dicatat di [SECURITY.md](SECURITY.md).
