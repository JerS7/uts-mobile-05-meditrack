# Changelog — MediTrack (HT-05)

Seluruh perubahan penting dari baseline Proyek UTS hingga rilis Proyek UAS dicatat pada dokumen ini.

## [v2.0.0-uas] — 2026-12-16 (Proyek UAS — Tahap II)

### Ditambahkan
- **Halaman Detail Catatan (`DetailScreen`)**: rute `detail/{id}` dengan observasi Room `observeById(id)`, menampilkan seluruh atribut catatan, tombol **Ubah**, tombol **Hapus** dengan dialog konfirmasi, serta *snackbar* **Urungkan**.
- **Pencarian & Filter Berbasis Query Room**: query `observeFiltered(query, status, date)` di `MedicationDao` (mendukung pencarian teks `LIKE ... ESCAPE '\'`, filter status `Semua / Diminum / Terlewat`, dan filter tanggal) serta pemisahan *empty state* antara database kosong dan hasil filter kosong.
- **Ringkasan Dashboard Berbasis Query Agregat Room**: query `observeCounts(date)` dengan pilihan cakupan **Hari ini** dan **Semua** pada Beranda.
- **Autentikasi Pengguna (Google & Email Lokal)**:
  - Layar Login minimalis (`LoginScreen`) mendukung **Masuk dengan Google** (Android Credential Manager + pemilih Akun Google sistem) dan **Masuk / Daftar menggunakan Email & Kata sandi lokal** (hash SHA-256 + salt acak).
  - Sesi tersimpan lokal di perangkat sehingga aplikasi tetap berfungsi penuh saat *offline*, dilengkapi dialog **Akun Aktif** dan tombol **Keluar akun** di Beranda.
- **Evaluasi Ketepatan Jadwal (±10 Menit)**: penilaian otomatis `ScheduleJudgment` (`Sesuai jadwal`, `Tidak sesuai / Terlambat / Lebih awal`, `Terlewat`) yang tampil secara *live* di form Catat, kartu catatan, dan layar Detail.
- **Pengingat Fleksibel & Migrasi Database v3 → v4**:
  - Pilihan frekuensi pengingat: **Sekali saja**, **Setiap hari**, dan **Hari tertentu dalam seminggu** (bitmask `Sen`–`Min`, mis. 2x seminggu).
  - Pengecekan anti-duplikat pengingat untuk obat, jam, dan hari yang beririsan.
  - Pengecekan otomatis `hasRecordForSchedule` agar pengingat tidak berbunyi bila dosis pada jam jadwal tersebut sudah dicatat hari ini.
- **Alarm Pengingat Berdering Berulang**: kanal notifikasi baru `medication_alarm_v2` menggunakan `AudioAttributes.USAGE_ALARM`, nada dering `TYPE_ALARM`, pola getar, `FLAG_INSISTENT` (berdering hingga direspons atau batas 5 menit), serta 3 tombol aksi langsung (**Sudah diminum**, **Tunda 5 mnt**, **Terlewat**).

### Diubah
- **Redesign Antarmuka *Warm Wellness***: mengganti tema teal klinis rumah sakit, ikon salib `+`, dan garis monitor EKG dengan palet **hijau sage botanikal**, latar **krem/linen hangat**, kartu putih gading, aksen peach/amber, header editorial bersih di sub-halaman, *soft pill switcher*, dan navigasi bawah *floating pill dock*.
- **Data Contoh Kembali ke Data Simulasi (Migrasi DB v2 → v3)**: `Obat Simulasi A`, `Obat Simulasi B`, dan `Obat Simulasi C` dengan catatan simulasi sesuai batas keselamatan.

### Dihapus
- Kode state sementara sisa UTS (`MediTrackState.kt` dan `MediTrackStateTest.kt`) karena seluruh data telah dikelola secara persisten oleh Room Database.

## [v1.1.0-dev] — 2026-11-12 (Transisi UTS → UAS)
- Menyatukan penyimpanan catatan, katalog referensi 30 nama, dan pengingat ke satu database Room `meditrack.db` (migrasi v1 → v2).
- Menambahkan kolom `date` pada catatan, navigasi 4 tab (`NavHost`), form Ubah catatan, filter riwayat, serta aksi notifikasi awal.
- Mengubah instalasi awal menjadi *empty state* dengan tombol **Isi data contoh** opsional.

## [v1.0.0-uts] — 2026-10-29 (Baseline Proyek UTS — Tahap I)
- Prototipe awal MediTrack (Kelompok 05 / HT-05) dengan Jetpack Compose, Material 3, formulir pencatatan obat, validasi input, daftar `LazyColumn`, ringkasan kepatuhan, penyimpanan Room awal, dan katalog pencarian nama lokal.
- Ditandai pada commit `d30c464` dengan tag Git `v1.0.0-uts`.
