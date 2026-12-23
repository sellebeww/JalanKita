# Keamanan JalanKita

Tinjauan per 23 Desember 2026 atas [schema.sql](../supabase/schema.sql) dan kode Android. Policy diuji pada Postgres lokal. Belum ada proyek Supabase yang terhubung, jadi Storage API, batas ukuran, dan konfigurasi Auth belum diuji langsung.

## Tinjauan RLS

RLS aktif pada ketiga tabel. Peran `anon` tidak punya akses ke tabel mana pun.

| Tabel | Baca | Tambah | Ubah | Hapus |
|---|---|---|---|---|
| `profiles` | Milik sendiri | Milik sendiri | Milik sendiri | Tidak ada policy |
| `reports` | Milik sendiri | Milik sendiri, status harus `PENDING` | Milik sendiri, hanya `description`, `street_name`, `photo_url`, `updated_at` | Tidak ada policy |
| `notifications` | Milik sendiri | Hanya lewat trigger | Milik sendiri, hanya `is_read` | Tidak ada policy |

Warga tidak dapat mengubah status, koordinat, atau pemilik laporan. Pengelola mengubah status lewat dashboard atau `service_role`, yang melewati RLS.

## Tinjauan storage

Bucket `report-images`:

| Aspek | Aturan |
|---|---|
| Akses | Privat. Sebelumnya publik |
| Baca, unggah, timpa, hapus | Hanya pemilik, di folder `{user_id}/` |
| Ukuran | Maksimal 5 MB (5.242.880 byte) per file |
| Tipe | `image/jpeg`. Sebelumnya PNG juga diterima, padahal aplikasi hanya mengirim JPEG |

**Temuan yang diperbaiki.** Bucket sebelumnya publik dan policy bacanya berlaku untuk semua peran. Siapa pun, termasuk tanpa login, dapat mendaftar semua foto beserta ID pengguna dan ID laporan pada path-nya. Tidak ada fitur yang memerlukan akses itu.

**Dampak perubahan.** `photo_url` kini berisi URL yang memerlukan token pemiliknya. Aplikasi menampilkan file lokal; jika file lokal hilang, yang muncul ilustrasi kategori. Memulihkan foto di perangkat baru memerlukan signed URL. Pengelola melihat foto lewat dashboard Supabase.

Jika versi lama skema pernah dipasang, jalankan ulang `schema.sql`: bucket diubah menjadi privat dan policy lama dihapus. Salinan yang sudah terunduh atau tersimpan di cache tidak ikut tertarik.

## Kontrol di aplikasi

- EXIF terbuang saat foto dikodekan ulang, dijaga oleh `PhotoStorageTest`.
- Kredensial dibaca dari `local.properties` yang diabaikan Git. Hanya kunci publik/anon yang boleh dipakai.
- Kunci Google Maps, jika dipakai, perlu dibatasi pada nama paket dan sertifikat aplikasi.

## Risiko yang tersisa

| Risiko | Saran |
|---|---|
| Pencadangan Android menyertakan semua data aplikasi | Putuskan antara mematikan pencadangan dan mempertahankan pemulihan laporan lokal |
| Pembuangan EXIF hanya terjadi di aplikasi; klien lain dapat mengunggah JPEG dengan EXIF ke foldernya sendiri | Proses ulang di server sebelum foto dibagikan ke pihak lain |
| Jumlah file dan laporan per akun tidak dibatasi | Tambahkan kuota sebelum dibuka untuk umum |
| Batas deskripsi 300 karakter hanya ada di UI | Tambahkan `check` di database |
| `photo_url` dapat diisi URL sembarang oleh pemilik laporan | Pengelola membuka foto dari bucket, bukan dari URL ini |
| Password akun lokal memakai SHA-256 satu putaran dan dapat direset tanpa verifikasi | Pakai akun lokal hanya untuk pemakaian tanpa server |
| Laporan yang sudah terkirim dan akun belum dapat dihapus dari aplikasi | Tambahkan sebelum dibuka untuk umum |

## Menjalankan uji

```bash
supabase/tests/rls_test.sh                # memerlukan Docker
./gradlew connectedDebugAndroidTest       # memerlukan perangkat atau emulator
```

Uji RLS memakai Postgres sekali pakai dengan tiruan skema `auth` dan `storage`. Yang diuji adalah policy dan konfigurasi bucket, bukan Storage API.

## Melaporkan celah

Kanal pelaporan belum ditentukan. Jangan menyertakan foto, koordinat, atau data warga dalam issue publik.
