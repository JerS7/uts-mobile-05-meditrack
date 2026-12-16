# MediTrack — Pencatatan Kepatuhan Konsumsi Obat (HT-05)

Aplikasi Android untuk mencatat konsumsi obat, memantau ketepatan waktu terhadap jadwal, dan mengatur alarm pengingat yang fleksibel secara **offline-first** menggunakan **Kotlin, Jetpack Compose, Material 3, Navigation Compose, dan Room Database**.

- **Mata Kuliah**: Pemrograman Bergerak (`SSI3140`) — Proyek UAS Tahap II (lanjutan dari Proyek UTS)
- **Studi Kasus**: Studi Kasus 5 | `HT-05` — MediTrack
- **Program Studi**: Sistem Informasi, Fakultas Teknologi dan Desain, Universitas Ma Chung
- **Kelompok 05**:
  - **Jeremia** (`JerS7`) — NIM: *(konfirmasi di [docs/CONTRIBUTIONS.md](docs/CONTRIBUTIONS.md))*
  - **Yoga** (`Heka`) — NIM: *(konfirmasi di [docs/CONTRIBUTIONS.md](docs/CONTRIBUTIONS.md))*
- **Rilis APK Unduhan (UAS)**: [UAS_PemrogramanBergerak_HT-05_MediTrack.apk](https://github.com/JerS7/uts-mobile-05-meditrack/releases/download/v2.0.0-uas/UAS_PemrogramanBergerak_HT-05_MediTrack.apk) ([Halaman Rilis `v2.0.0-uas`](https://github.com/JerS7/uts-mobile-05-meditrack/releases/tag/v2.0.0-uas))
- **Tag Baseline UTS**: `v1.0.0-uts` (commit `d30c464`)

---

## 1. Latar Belakang, Pengguna Sasaran, Tujuan, dan Batas Keselamatan

- **Latar Belakang**: Pengguna sering lupa apakah obat pada jadwal tertentu sudah diminum atau terlewat, serta sulit memantau apakah waktu minumnya sesuai dengan jadwal yang diberikan tenaga kesehatan.
- **Pengguna Sasaran**: Individu dewasa dan pendamping/keluarga yang membutuhkan pencatatan mandiri kepatuhan konsumsi obat harian maupun mingguan.
- **Tujuan**: Membantu pengguna mencatat nama/alias obat, tanggal, waktu jadwal, waktu aktual, status (`Diminum` / `Terlewat`), catatan opsional, melihat ringkasan kepatuhan dan ketepatan waktu (±10 menit), serta mengatur alarm pengingat fleksibel yang tersimpan lokal di perangkat.
- **Batas Keselamatan**:
  - Proyek menggunakan **data simulasi** (`Obat Simulasi A/B/C`) dan tidak menyimpan rekam medis nyata.
  - Aplikasi **dilarang** menentukan dosis, mengganti resep, merekomendasikan obat, atau membuat keputusan terapi/diagnosis klinis.
  - Saran nama pada form hanyalah pencocokan teks ejaan lokal, bukan rekomendasi pengobatan. Penilaian ±10 menit hanya mengukur ketepatan terhadap jadwal yang dimasukkan pengguna, bukan penilaian klinis.

---

## 2. Perubahan dari UTS Menuju UAS

| Aspek | Baseline UTS (`v1.0.0-uts`) | Versi UAS (`v2.0.0-uas`) |
| --- | --- | --- |
| **Layar & Navigasi** | Prototipe satu layar utama | 5 layar terhubung via **Navigation Compose** (`Beranda`, `Catat`, `Pengingat`, `Riwayat`, `Detail`) + layar **Login** |
| **Penyimpanan Data** | State sementara + DB v1 tanpa tanggal | **Room Database v4** persisten dengan migrasi `1→2→3→4`, kolom tanggal, dan skema terekspor (`schemas/`) |
| **Operasi CRUD** | Tambah & tampil dasar | **CRUD lengkap**: Create (form), Read (daftar & Detail by ID), Update (memuat data lama), Delete (dialog konfirmasi + *Urungkan*) |
| **Pencarian & Filter** | Pencarian katalog di form | Pencarian nama/alias, filter status (`Semua/Diminum/Terlewat`), dan filter tanggal langsung lewat query Room (`observeFiltered`) |
| **Ringkasan Dashboard** | Hitungan sederhana di memori | 4 ringkasan berbasis query agregat Room (`observeCounts`) dengan cakupan **Hari ini** dan **Semua** |
| **Evaluasi Jadwal** | Belum ada | Penilaian otomatis **Sesuai / Tidak sesuai jadwal** (toleransi **±10 menit**) di form, kartu, dan Detail |
| **Pengingat & Alarm** | Pengingat harian sederhana (*ping* sekali) | Frekuensi fleksibel (**Sekali saja / Setiap hari / Hari tertentu**), anti-duplikat, lewati otomatis jika sudah dicatat hari ini, dan **alarm berdering berulang (`USAGE_ALARM` + `FLAG_INSISTENT`)** + **Tunda 5 mnt** |
| **Autentikasi** | Belum ada | **Login Google** (Credential Manager + pemilih akun sistem) & **Email + Kata sandi lokal** (SHA-256 + salt), sesi tersimpan offline + Logout |
| **Desain UI** | Tema klinis teal & ornamen rumah sakit | Tema **Warm Wellness** (hijau sage, krem hangat, peach/amber, header editorial, *floating pill dock*) |

---

## 3. Daftar Layar dan Fitur Utama

1. **Login (`LoginScreen`)**: Masuk/Daftar menggunakan Email & Kata sandi lokal (offline) atau **Masuk dengan Google**. Setelah masuk sekali, sesi tersimpan di perangkat.
2. **Beranda / Dashboard (`HomeScreen`)**: Sapaan personal + tombol akun/Logout, pemilih cakupan **Hari ini / Semua**, kartu ringkasan kepatuhan (`Catatan`, `Diminum`, `Terlewat`, `Kepatuhan %`), kartu pengingat berikutnya dengan hitungan mundur, tombol cepat, dan linimasa catatan hari ini (atau *empty state* dengan tombol **Isi data contoh**).
3. **Catat / Ubah (`LogScreen`)**: Form input nama obat/suplemen (dengan saran ejaan lokal), Tanggal (maksimal hari ini), Waktu Jadwal, Waktu Aktual (otomatis nonaktif untuk `Terlewat`), status `Diminum`/`Terlewat`, *live preview* ketepatan ±10 menit, catatan opsional, **Tambah Catatan** / **Simpan Perubahan**, dan **Reset** / **Batal**.
4. **Pengingat (`ReminderScreen`)**: Buat, ubah, aktifkan/nonaktifkan, dan hapus pengingat dengan pilihan **Setiap hari**, **Hari tertentu** (`Sen`–`Min`), atau **Sekali saja**. Alarm berbunyi berulang dengan tombol **Sudah diminum**, **Tunda 5 mnt**, dan **Terlewat**.
5. **Riwayat (`HistoryScreen`)**: `LazyColumn` semua catatan dikelompokkan per tanggal (*Hari ini*, *Kemarin*, lalu tanggal), pencarian nama/alias, filter status & tanggal berbasis query Room, ringkasan hasil filter, dan *empty state* terpisah.
6. **Detail Catatan (`DetailScreen`)**: Menampilkan seluruh atribut catatan (termasuk penjelasan ketepatan jadwal ±10 menit), tombol **Ubah**, dan tombol **Hapus** dengan dialog konfirmasi + *Urungkan*.

Detail alur navigasi dan diagram struktur Room Database tersedia di **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** dan wireframe awal di **[docs/wireframe.png](docs/wireframe.png)**.

---

## 4. Model Data dan Struktur Room Database (`meditrack.db`, Versi 4)

Entity utama: `MedicationEntity` (tabel `medication_records`, dipetakan ke model domain `MedicationRecord`):

| Kolom | Tipe | Keterangan |
| --- | --- | --- |
| `sequence` | `Long` (PK auto-generate) | Urutan penambahan catatan |
| `id` | `String` (Unique Index) | ID unik catatan (UUID atau deterministik per pengingat & tanggal) |
| `date` | `String` | Tanggal dosis (`yyyy-MM-dd` waktu lokal) |
| `name` | `String` | Nama atau alias obat (maks. 60 karakter) |
| `scheduledTime` | `String` | Waktu jadwal konsumsi (format 12 jam) |
| `actualTime` | `String?` | Waktu aktual; `null` untuk status `MISSED` |
| `status` | `String` (`DoseStatus`) | `TAKEN` (Diminum) atau `MISSED` (Terlewat) |
| `note` | `String` | Catatan opsional (maks. 160 karakter) |

Tabel pendukung dalam database yang sama:
- `reminders` (`MedicationReminder`): `id`, `medicine`, `hour`, `minute`, `enabled`, `repeatMode` (`ONCE`/`DAILY`/`WEEKLY`), `daysMask` (bitmask hari `Sen`–`Min`).
- `medicines` (`CatalogMedicine`): katalog 30 nama referensi untuk bantuan ketik lokal.

---

## 5. Cara Menjalankan Aplikasi

### Opsi A — Pasang APK Langsung (Android 7.0+ / API 24+)
Unduh [UAS_PemrogramanBergerak_HT-05_MediTrack.apk](https://github.com/JerS7/uts-mobile-05-meditrack/releases/download/v2.0.0-uas/UAS_PemrogramanBergerak_HT-05_MediTrack.apk) dan pasang di perangkat Android Anda.

### Opsi B — Build & Jalankan dari Source Code (Windows / Android Studio)
1. Buka proyek `d:\MediTrack` di Android Studio (JDK 17+ / JBR bawaan Android Studio) atau hubungkan perangkat Android dengan **USB Debugging** aktif.
2. Jalankan skrip PowerShell di folder proyek:
   ```powershell
   .\run-android.ps1
   ```
   Untuk build & unit test tanpa memasang ke HP:
   ```powershell
   .\run-android.ps1 -BuildOnly
   ```
   Untuk menjalankan seluruh pengujian Gradle secara manual:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest
   ```

---

## 6. Dokumentasi Terkait, Pengujian, dan Keterbatasan

- **Arsitektur, Alur Navigasi, & Rancangan Database**: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- **Daftar Screenshot**: [docs/screenshots/README.md](docs/screenshots/README.md) *(catatan: screenshot lama tersedia di `docs/screenshots/`; disarankan memperbarui tangkapan layar versi *Warm Wellness* akhir sebelum pengumpulan final)*
- **Skenario & Hasil Pengujian (22+ skenario)**: [docs/test-cases.md](docs/test-cases.md)
- **Kontribusi Anggota**: [docs/CONTRIBUTIONS.md](docs/CONTRIBUTIONS.md)
- **Penggunaan AI**: [docs/AI_USAGE.md](docs/AI_USAGE.md)
- **Riwayat Perubahan**: [CHANGELOG.md](CHANGELOG.md)

### Keterbatasan Aplikasi
- Data catatan dan akun email lokal tersimpan di perangkat (tidak disinkronkan ke cloud/server) agar aplikasi tetap berjalan penuh tanpa koneksi internet.
- Login Google memakai pemilih Akun Google perangkat secara bawaan apabila `google_web_client_id` OAuth Google Cloud belum diisi di `strings.xml`.
- Aplikasi tidak memiliki kolom dosis numerik/satuan miligram sesuai batas keselamatan (skenario input angka negatif/huruf pada kolom dosis dicatat sebagai N/A pada dokumen pengujian).
- Katalog saran nama hanya menyediakan 30 nama referensi lokal; nama obat lain tetap dapat diketik bebas oleh pengguna.
