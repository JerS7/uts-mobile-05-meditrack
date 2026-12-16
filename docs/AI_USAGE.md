# Penggunaan AI - MediTrack

Status: draf disclosure yang disusun 29 Oktober 2026 dari percakapan pengembangan dan riwayat Git lokal. Daftar ini perlu direview kedua anggota dan ditambah jika ada penggunaan AI di layanan atau percakapan lain.

AI digunakan untuk pemeriksaan kode, implementasi fitur, perbaikan, pengujian, dan penyusunan dokumentasi; cakupannya mencakup kode yang diadopsi langsung. Dokumen ini tidak membatasi peran AI menjadi sekadar saran.

Alat yang digunakan: OpenAI Codex dan Anthropic Claude. Berdasarkan konfirmasi anggota kelompok, Claude membantu membangun formulir pencatatan dan tombol Reset, sedangkan Codex menambahkan data dummy dan memperbaiki serta mengembangkan fitur. Rincian bantuan Codex dicatat dalam tabel berikut. Versi model dan tanggal sesi Claude belum dikonfirmasi.

## Catatan penggunaan

Tanggal fitur di bawah mengikuti commit terkait, **bukan timestamp prompt yang terverifikasi**. Prompt ditulis sebagai ringkasan, bukan transkrip verbatim. Tanggal/model sesi asli perlu dikonfirmasi dari riwayat percakapan sebelum pengumpulan.

| Tanggal rujukan | Alat AI | Ringkasan prompt | Kode/ide yang digunakan | Modifikasi dan pemahaman mahasiswa |
| --- | --- | --- | --- | --- |
| Belum dikonfirmasi | Claude | Bangun formulir pencatatan obat dan tombol Reset | Formulir pencatatan serta tombol untuk mengembalikan input ke kondisi awal | Peran Claude dikonfirmasi pengguna; prompt asli, tanggal, versi model, serta penjelasan modifikasi mahasiswa masih perlu dilengkapi |
| Belum terverifikasi | Codex | Periksa repo, clone lokal, perbaiki compile dan run | Bantuan penyiapan proyek dan diagnosis build | Detail perubahan awal serta penjelasan mahasiswa perlu dikonfirmasi |
| 2026-10-29, `05aa3e0` | Codex | Buat Scheduled, Taken, Missed menerima data; hapus data awal dan warning | Ringkasan mengikuti catatan dan alur input | Pengguna melaporkan pengujian berhasil; uraian review kode oleh mahasiswa belum dicatat |
| 2026-10-29, `9dd93d3` | Codex | Implementasikan database dan pencarian minimal 20 nama obat | Room catatan dan katalog terpisah berisi 30 nama, pencocokan nama | Pengguna meminta pemisahan katalog; pemahaman DAO, query, dan persistensi perlu ditulis mahasiswa |
| 2026-10-29, `fbec68b` | Codex | Tambahkan pengingat obat dan gabungkan ke Log Medication Record | Penyimpanan jadwal, alarm/notifikasi, kontrol pengingat dalam form | Integrasi form dilakukan sesuai revisi pengguna; penjelasan izin dan penjadwalan perlu dikonfirmasi mahasiswa |
| 2026-10-29, `9a154b5` | Codex | Tambahkan LazyColumn dan minimal tiga dummy; gunakan nama obat | LazyColumn, seed tiga catatan, pembaruan nama dummy, tes terkait | Nama direvisi atas permintaan pengguna menjadi Paracetamol, Ascorbic acid (Vitamin C), Loratadine; pemahaman key dan pencegahan duplikasi perlu ditulis mahasiswa |
| 2026-11-12, belum di-commit | Claude Code (Claude Opus 5.5) | Analisis apakah aplikasi bekerja; lalu kerjakan semua perbaikan besar yang disarankan, tanpa commit/push | Tanggal pada catatan dan migrasi database v1 ke v2, satu database gabungan, ubah/hapus catatan, filter riwayat, navigasi empat halaman, tombol Sudah diminum/Terlewat pada notifikasi, empty state awal dengan tombol data contoh, teks ke strings.xml, perbaikan bug kecil pengingat dan form, tes dan dokumentasi | Belum direview mahasiswa; tes perangkat belum dijalankan; pemahaman migrasi, navigasi, dan alur notifikasi perlu ditulis mahasiswa |
| 2026-10-29 | Codex | Bandingkan proyek dengan PDF studi kasus 5 dan siapkan berkas sebelum commit, selain APK unduhan | Draf README, CONTRIBUTIONS, AI_USAGE, test-cases, checklist, bahan presentasi; pengelompokan aset lama | Belum direview mahasiswa; identitas, kontribusi, hasil manual, serta tanggal penggunaan AI harus dikonfirmasi |

## Catatan penggunaan UAS

Satu baris per tahap pekerjaan UAS. Kolom "Modifikasi/pemahaman mahasiswa" sengaja dikosongkan untuk diisi sendiri oleh anggota kelompok.

| Tanggal | Alat AI | Prompt ringkas | Tujuan | Bagian yang diadopsi | Modifikasi/pemahaman mahasiswa |
| --- | --- | --- | --- | --- | --- |
| 2026-12-10 | Claude Code (Claude Opus 5.5) | Tahap A: buat layar Detail untuk satu catatan, daftarkan rute `detail/{id}`, konfirmasi hapus, dan tes UI | Memenuhi syarat UAS "lihat detail" (read by ID) dan alur hapus dengan konfirmasi | `DetailScreen.kt`; query `observeById` di DAO dan `recordDetail` di ViewModel; rute Detail di `MediTrackApp.kt`; `DeleteRecordDialog` dan `NotFound` di `Components.kt`; kartu Riwayat/Beranda dapat diketuk; `DetailUiTest` dan tes `observeByIdFollowsEditsAndReportsDeletion` | |
| 2026-12-10 | Claude Code (Claude Opus 5.5) | Tahap B: tambah pencarian nama obat di Riwayat dan pindahkan pencarian serta filter ke query DAO | Memenuhi syarat UAS pencarian/filter dengan query database yang relevan | Query `observeFiltered` (LIKE dengan ESCAPE, status, tanggal); `HistoryFilter` dan alur `flatMapLatest` di ViewModel; kolom cari dengan tombol hapus teks dan tombol "Hapus semua filter"; empty state berbeda untuk database kosong dan hasil kosong; tes database, tes unit `HistoryFilter`, dan tes UI Riwayat | |
| 2026-12-10 | Claude Code (Claude Opus 5.5) | Tahap C: ringkasan Beranda dihitung dari database dengan pilihan Hari ini/Semua, serta nama dan deskripsi aplikasi | Ringkasan tidak lagi tampil 0 saat database berisi catatan hari lain, dan berubah otomatis setelah tambah/ubah/hapus | Query agregat `observeCounts` (COUNT) dan `RecordCounts`; `summary(date)` di ViewModel; `SummaryScope` dan SegmentedButton Hari ini/Semua di Beranda; teks nama/deskripsi aplikasi; tes database jumlah setelah tambah/ubah/hapus dan tes UI pilihan ringkasan | |
| 2026-12-10 | Claude Code (Claude Opus 5.5) | Tahap D: kembalikan data contoh ke nama simulasi tanpa merusak migrasi 1 ke 2, buat migrasi 2 ke 3 dan tesnya, hapus kode sisa UTS | Data contoh memakai data simulasi sesuai batas keselamatan; database pengguna lama ikut diperbarui dengan aman | Data contoh "Obat Simulasi A/B/C" dengan catatan "Data simulasi"; database versi 3 dengan `migration2To3` (hanya UPDATE nama/catatan pada ID data contoh); skema `3.json`; `MigrationTest` 1 ke 3 dan 2 ke 3; penghapusan `MediTrackState.kt` dan tesnya; nama contoh di tes dan preview. Katalog saran nama belum diubah karena menunggu keputusan kelompok | |
| 2026-12-10 | Claude Code (Claude Opus 5.5) | Percantik UI agar lebih menarik tetapi tetap bernuansa medis | Tampilan aplikasi lebih memikat untuk demo tanpa mengubah fungsi | Palet teal dengan gradien (`BrandGradient`, `PageGradient`); motif kapsul dua warna (`drawCapsule`, `CapsuleIcon`, `CapsuleBadge`) pada logo, kartu catatan, Detail, dan ilustrasi empty state; cahaya mint di banner; kartu catatan dengan strip warna status dan panah; tombol utama bergradien; cincin ringkasan bergradien dan angka lebih besar; navigasi bawah membulat dengan bayangan; transisi halaman dan animasi daftar (`animateItem`) | |

## Verifikasi dan tanggung jawab

- Build dan tes yang dilakukan melalui agen dicatat sebagai pengujian berbantuan AI di [test-cases](test-cases.md), bukan pengujian manual mahasiswa.
- Kedua anggota perlu menjelaskan model, state, validasi, LazyColumn, rumus persentase, serta perbedaan data sementara dan Room.
- Isi kolom pemahaman dengan penjelasan sendiri setelah membaca dan mencoba kode. Jangan menandai review atau modifikasi mandiri selesai jika belum dilakukan.
- Bantuan Claude pada formulir dan Reset dicatat berdasarkan konfirmasi pengguna. Tambahkan penggunaan AI lain untuk desain/wireframe apabila ada.
