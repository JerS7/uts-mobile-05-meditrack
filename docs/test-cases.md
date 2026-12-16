# Skenario dan Hasil Pengujian UAS — MediTrack (HT-05)

Diperbarui **16 Desember 2026** untuk rilis UAS **`v2.0.0-uas`** (navigasi 5 layar + Login, Room Database v4, CRUD lengkap, pencarian/filter berbasis query Room, ringkasan Dashboard Hari ini/Semua, evaluasi ketepatan jadwal ±10 menit, pengingat fleksibel Sekali/Harian/Hari tertentu, alarm berdering + Tunda 5 mnt, serta UI *Warm Wellness*).

---

## 1. Bukti Pengujian Otomatis & Perangkat yang Tersedia

- **16 Desember 2026 (`v2.0.0-uas`, commit `685357b`)**:
  - `./gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest`: **BUILD SUCCESSFUL**, 0 gagal, 0 error.
  - Cakupan **Unit Test (`app/src/test`)**:
    - `UserSessionTest` (3 tes): derivasi nama dari email, persistensi sesi *offline* & *sign out*, registrasi/login Email lokal dengan hash SHA-256 + salt, penolakan email invalid/duplikat/sandi pendek/sandi salah.
    - `RecordStatsTest` (6 tes): perhitungan ringkasan & pembulatan ke bawah, empty summary, mapping filter status & escape karakter `LIKE` (`%`, `_`, `\`), serta **evaluasi ketepatan jadwal ±10 menit** (tepat waktu, ±10 mnt, >10 mnt terlambat/lebih awal, lintas tengah malam, dan dosis terlewat).
    - `ReminderTimeTest` (6 tes): penjadwalan hari ini/besok, lintas tengah malam & zona waktu, DST, penolakan waktu invalid, **pengingat mingguan (mis. 2x seminggu Senin & Kamis)**, dan penolakan pengingat mingguan tanpa hari.
    - `MedicationFormStateTest` (9 tes): validasi input wajib, tanggal masa depan, status terlewat, mode ubah mempertahankan ID, prefill notifikasi, konversi waktu 12/24 jam.
    - `DatesTest` (5 tes) & `ExampleUnitTest` (1 tes).
  - Cakupan **Instrumented / UI & DB Test (`app/src/androidTest`, terkompilasi bersih di `assembleDebugAndroidTest`)**:
    - `MedicationDatabaseTest` (termasuk `observeFiltered`, `observeCounts`, `observeById`, persistensi buka-tutup DB, dan `hasRecordForSchedule`).
    - `MigrationTest` (migrasi v1→v4, v2→v4, dan v3→v4).
    - `ReminderDatabaseTest` (simpan, edit mode `WEEKLY` + `daysMask`, nonaktifkan, hapus).
    - `DetailUiTest`, `EditDeleteUiTest`, `MedicationListTest`, `MedicineSearchUiTest`, `MedicineCatalogTest`, `ExampleInstrumentedTest`.
  - **Instalasi & Verifikasi Perangkat Fisik (`140892558F007664`)**: APK `app-debug.apk` terpasang (`adb install -r` berhasil), aplikasi terbuka normal tanpa crash (`Status: ok`, 0 error di `logcat AndroidRuntime:E`), Login Google dan tampilan *Warm Wellness* terverifikasi langsung pada perangkat.
- **12 November 2026 (versi pra-UAS pada TECNO CM7 Android 16)**: `connectedDebugAndroidTest` 15 tes lulus (0 gagal), migrasi v1→v2 terverifikasi pada perangkat nyata.

---

## 2. Daftar Skenario Pengujian Minimum UAS (26 Skenario)

Mencakup seluruh **16 skenario minimum Bagian 11 PDF** ditambah skenario fitur tambahan UAS (Login, ketepatan ±10 menit, pengingat fleksibel, dan alarm berdering).

| ID | Skenario / Langkah | Hasil yang Diharapkan | Cakupan Otomatis / Status |
| --- | --- | --- | --- |
| TC-01 | Aplikasi pertama dibuka (belum login) | Layar Login tampil tanpa crash dengan opsi Email/Kata sandi lokal dan Masuk dengan Google | Terverifikasi langsung di perangkat `140892558F007664` |
| TC-02 | Daftar akun Email lokal (sandi < 6 karakter, lalu valid ≥ 6 karakter) | Sandi pendek ditolak dengan pesan kesalahan; pendaftaran valid langsung masuk ke Beranda | Dicakup `UserSessionTest` |
| TC-03 | Keluar akun lalu masuk lagi via Masuk dengan Google (atau Email lokal), tutup & buka ulang saat offline | Dialog Akun Google perangkat muncul; setelah masuk, sesi bertahan saat aplikasi dibuka ulang tanpa internet | Dicakup `UserSessionTest` + uji perangkat |
| TC-04 | Database kosong pada Beranda | Empty state `"Belum ada catatan"`, ringkasan `0` & `0%`, tombol **Catat obat** dan **Isi data contoh** tampil | Dicakup `MedicationListTest` |
| TC-05 | Tekan **Isi data contoh** (dan coba tekan lagi bila kosong) | 3 data simulasi (`Obat Simulasi A/B/C`) ditambahkan untuk hari ini: `3` Catatan, `2` Diminum, `1` Terlewat, `66%`; tanpa duplikasi | Dicakup `MedicationDatabaseTest` |
| TC-06 | Membuka daftar Riwayat (`LazyColumn`) | Daftar catatan tampil dikelompokkan per tanggal (*Hari ini*, *Kemarin*, lalu tanggal) | Dicakup `MedicationListTest` |
| TC-07 | Membuka form Catat (tambah) | Komponen form tampil (Nama, Tanggal, Waktu Jadwal, Waktu Aktual, Status, Catatan, Tambah Catatan, Reset) | Dicakup UI & unit test |
| TC-08 | Menyimpan input valid (`Obat Simulasi A`, hari ini, jadwal `08:00 AM`, aktual `08:05 AM`, Diminum) | Pesan berhasil tampil; form direset; catatan muncul di Beranda & Riwayat; ringkasan bertambah | Dicakup `MedicationFormStateTest` & DB test |
| TC-09 | Input wajib kosong (nama kosong/spasi, waktu jadwal kosong, atau waktu aktual kosong saat Diminum) | Pesan kesalahan tampil pada kolom terkait; data tidak disimpan dan tidak crash | Dicakup `MedicationFormStateTest` |
| TC-10 | Input tanggal di masa depan / teks tanggal tidak valid | Pemilih tanggal menonaktifkan hari setelah hari ini; input tanggal masa depan ditolak tanpa crash | Dicakup `MedicationFormStateTest` |
| TC-11 | Input angka berisi huruf / nilai negatif pada kolom numerik | **N/A** — aplikasi sengaja tidak memiliki kolom dosis numerik sesuai batas keselamatan HT-05; waktu dipilih lewat picker (`00:00` valid) | N/A (dicatat sesuai batas keselamatan) |
| TC-12 | Evaluasi ketepatan jadwal (±10 menit): jadwal `08:00 AM`, aktual `08:08 AM` vs `08:25 AM` | `08:08 AM` tampil badge hijau **Sesuai jadwal (+8 menit)**; `08:25 AM` tampil badge amber **Tidak sesuai (Terlambat 25 menit)** secara *live* di form, kartu, dan Detail | Dicakup `RecordStatsTest` |
| TC-13 | Pilih status **Terlewat** setelah mengisi waktu aktual | Kolom Waktu Aktual otomatis kosong & nonaktif; catatan tersimpan tanpa waktu aktual dengan badge **Tidak sesuai • Terlewat** | Dicakup `MedicationFormStateTest` & `DetailUiTest` |
| TC-14 | Membuka Detail catatan (ketuk kartu di Beranda atau Riwayat) | Seluruh field catatan tampil sesuai ID (termasuk baris **Ketepatan jadwal (±10 menit)**) | Dicakup `DetailUiTest` & `MedicationDatabaseTest.observeById` |
| TC-15 | Membuka form Ubah dari Detail | Form memuat data lama sesuai ID; tombol berubah menjadi **Simpan Perubahan** dan **Batal** | Dicakup `EditDeleteUiTest` & `MedicationFormStateTest` |
| TC-16 | Menyimpan perubahan pada form Ubah | Kembali ke Detail dengan data terbaru; posisi dalam hari sama tetap terjaga, jumlah catatan tidak bertambah | Dicakup `EditDeleteUiTest` & `MedicationDatabaseTest` |
| TC-17 | Membatalkan hapus pada dialog konfirmasi Detail | Menekan **Hapus** lalu **Batal** menutup dialog; catatan tidak terhapus | Dicakup `DetailUiTest` |
| TC-18 | Mengonfirmasi hapus lalu mencoba **Urungkan** | Menekan **Hapus** pada dialog menghapus catatan; menekan **Urungkan** di *snackbar* mengembalikan catatan dengan ID sama | Konfirmasi dicakup `DetailUiTest`; *Urungkan* siap uji manual |
| TC-19 | Pencarian nama/alias di Riwayat (termasuk huruf besar/kecil dan karakter `%`) | Hanya catatan yang namanya cocok tampil; karakter `%` dicari literal; tersedia tombol hapus teks & *empty state* hasil kosong | Dicakup `MedicationDatabaseTest.filteredQuery` & `MedicationListTest` |
| TC-20 | Filter status (`Diminum`/`Terlewat`) dan filter tanggal di Riwayat | Daftar & ringkasan filter diperbarui langsung dari query Room; tombol **Hapus semua filter** mengembalikan semua catatan | Dicakup `MedicationDatabaseTest` & `MedicationListTest` |
| TC-21 | Memeriksa Dashboard & toggle ringkasan **Hari ini / Semua** | Angka `Catatan`, `Diminum`, `Terlewat`, dan `%` diperbarui otomatis dari Room setelah tambah/ubah/hapus | Dicakup `MedicationDatabaseTest.counts` & `MedicationListTest` |
| TC-22 | Tutup penuh dan buka ulang aplikasi setelah menyimpan data | Seluruh catatan, pengingat, dan sesi login tetap tersimpan persisten | Dicakup `MedicationDatabaseTest.recordsSurviveClosing` & `ReminderDatabaseTest` |
| TC-23 | Pengingat fleksibel: buat pengingat **Hari tertentu** (mis. 2x seminggu: `Sen` & `Kam`) dan **Sekali saja** | Pengingat mingguan melompat ke hari terpilih berikutnya (bukan besok); pengingat sekali saja nonaktif otomatis setelah berbunyi | Dicakup `ReminderTimeTest` & `ReminderDatabaseTest` |
| TC-24 | Pencegahan pengingat duplikat | Menyimpan pengingat kedua dengan nama obat, jam, dan hari yang beririsan ditolak dengan pesan kesalahan | Diimplementasi di `ReminderManager.save` |
| TC-25 | Lewati alarm jika dosis sudah dicatat hari ini | Jika obat & jam jadwal tersebut sudah tercatat pada hari yang sama, alarm dilewati | Query dicakup `MedicationDatabaseTest.hasRecordForSchedule` |
| TC-26 | Alarm berdering berulang (`USAGE_ALARM` + `FLAG_INSISTENT`) & tombol aksi **Sudah diminum / Tunda 5 mnt / Terlewat** | Alarm berdering berulang + bergetar; **Tunda 5 mnt** menghentikan dering dan membunyikan ulang 5 menit kemudian; **Sudah diminum / Terlewat** menghentikan alarm dan langsung menyimpan catatan | Siap uji manual langsung pada perangkat |

---

## 3. Format Pencatatan Pelaksanaan Pengujian Manual Mahasiswa

Isi tabel di bawah setelah kedua anggota menjalankan verifikasi manual langsung di perangkat menggunakan APK rilis `UAS_PemrogramanBergerak_HT-05_MediTrack.apk`:

| ID | Tanggal | Penguji | Perangkat / Versi APK | Hasil Aktual | Status (Lulus/Gagal/N/A) | Bukti |
| --- | --- | --- | --- | --- | --- | --- |
| TC-01 s.d. TC-26 | *(isi saat uji manual)* | *(Jeremia / Yoga)* | `v2.0.0-uas` | | | |
