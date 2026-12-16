# Catatan Penggunaan AI — MediTrack (HT-05)

Dokumen ini mencatat penggunaan alat AI selama pengembangan Proyek UTS dan Proyek UAS secara transparan sesuai Bagian 15 (*Kebijakan Penggunaan AI*) Pedoman Proyek UAS.

Alat AI yang digunakan sepanjang proyek: **Anthropic Claude / Claude Code**, **OpenAI Codex**, dan **Google Antigravity (Gemini)**.

---

## 1. Catatan Penggunaan — Tahap UTS (Oktober – November 2026)

| Tanggal | Alat AI | Prompt | Tujuan | Bagian digunakan | Modifikasi/pemahaman |
| --- | --- | --- | --- | --- | --- |
| Okt 2026 *(konfirmasi)* | Claude | Bangun formulir pencatatan obat dan tombol Reset | Menyusun form input awal MediTrack | Formulir pencatatan serta tombol reset input | *(Diisi mahasiswa setelah review)* |
| 2026-10-29 (`05aa3e0`) | OpenAI Codex | Buat ringkasan Scheduled, Taken, Missed menerima data dinamis | Menghubungkan kartu ringkasan dengan daftar catatan | Alur input dan ringkasan dinamis | Diuji langsung pada perangkat oleh anggota kelompok |
| 2026-10-29 (`9dd93d3`) | OpenAI Codex | Implementasikan database Room dan pencarian minimal 20 nama obat | Penyimpanan lokal persisten & saran nama obat | Entity, DAO Room, dan katalog 30 nama referensi | Katalog dipisahkan sesuai arahan kelompok |
| 2026-10-29 (`fbec68b`) | OpenAI Codex | Tambahkan pengingat obat dan gabungkan ke form pencatatan | Menambah fitur pengingat minum obat | Penyimpanan pengingat, AlarmManager, dan notifikasi | Integrasi disesuaikan sesuai revisi anggota |
| 2026-10-29 (`9a154b5`) | OpenAI Codex | Tambahkan LazyColumn dan minimal tiga data dummy | Menampilkan daftar catatan dengan data contoh | LazyColumn, 3 data contoh, serta unit/DB test terkait | Nama data contoh direvisi sesuai permintaan kelompok |
| 2026-11-12 (`5b6f18f`) | Claude Code (Claude Opus 5.5) | Analisis aplikasi dan kerjakan perbaikan besar (tanggal, migrasi v1→v2, 4 tab navigasi, edit/hapus, filter riwayat, aksi notifikasi) | Meningkatkan stabilitas dan fitur inti menjelang UAS | Migrasi Room v1→v2, satu database gabungan, navigasi 4 halaman, ubah/hapus, filter riwayat, tombol notifikasi, pemindahan teks ke `strings.xml` | Diuji pada TECNO CM7 (`connectedDebugAndroidTest` 15 lulus) |

---

## 2. Catatan Penggunaan — Tahap UAS (Desember 2026)

> **Catatan integritas akademik**: Kolom *Modifikasi/pemahaman* pada baris di bawah mencantumkan keputusan/arahan mahasiswa selama sesi pengembangan; kedua anggota wajib membaca ulang seluruh kode dan melengkapi penjelasan pemahaman pribadi sebelum *defense*.

| Tanggal | Alat AI | Prompt | Tujuan | Bagian digunakan | Modifikasi/pemahaman |
| --- | --- | --- | --- | --- | --- |
| 2026-12-10 (`8f421e0`) | Claude Code (Claude Opus 5.5) | Tahap A–D: buat layar Detail (`detail/{id}`), pindahkan pencarian & filter ke query DAO, ringkasan Dashboard dari query `COUNT` (Hari ini/Semua), kembalikan data contoh ke simulasi (migrasi v2→v3), hapus sisa state UTS | Memenuhi seluruh spesifikasi teknis UAS HT-05 | `DetailScreen.kt`, `observeById`, `observeFiltered`, `observeCounts`, `SummaryScope`, migrasi Room v2→v3, `DetailUiTest`, `MigrationTest` | Data contoh dikembalikan ke `Obat Simulasi A/B/C` sesuai batas keselamatan |
| 2026-12-16 (`8f421e0`) | Google Antigravity (Gemini) | Audit proyek terhadap PDF UAS & logika aplikasi, lalu implementasikan Login Google, penilaian ketepatan jadwal ±10 menit, pengingat fleksibel (Sekali/Harian/Hari tertentu + anti-duplikat + lewati jika sudah dicatat), dan alarm berdering berulang + Tunda 5 mnt | Memenuhi kebutuhan tambahan dosen (login) dan memperbaiki celah logika pengingat/alarm & ketepatan waktu | `UserSession.kt`, `LoginScreen.kt`, `ScheduleJudgment` (`RecordStats.kt`), `MedicationReminder` & migrasi Room v3→v4, `ReminderTime.kt`, `ReminderManager.kt` (`medication_alarm_v2`, `USAGE_ALARM`, `FLAG_INSISTENT`, snooze 5 mnt), unit & DB test terkait | Mahasiswa menentukan toleransi ±10 menit, pengingat mingguan (mis. 2x seminggu), kebutuhan suara alarm berdering, serta memverifikasi langsung di HP Android |
| 2026-12-16 (`22fead2`) | Google Antigravity (Gemini) | Sederhanakan layar Login agar tidak penuh informasi berlebih, lalu tambahkan opsi Login & Daftar menggunakan Email & Kata sandi lokal (offline) selain Google | Membuat layar Login ringkas sekaligus menyediakan alternatif login offline di perangkat | Penyederhanaan `LoginScreen.kt`, `LocalAccountStore` + `PasswordHasher` (SHA-256 + salt) di `UserSession.kt`, `UserSessionTest` | Mahasiswa mengarahkan penyederhanaan UI Login dan memilih opsi Email & Kata sandi lokal |
| 2026-12-16 (`685357b`) | Google Antigravity (Gemini) | Redesign seluruh UI aplikasi agar tetap bertema kesehatan tetapi tidak kaku seperti rumah sakit (*Warm Wellness*) | Menghilangkan nuansa steril rumah sakit (teal bedah, salib `+`, garis EKG) menjadi tampilan wellness harian yang hangat | Pembaruan `Color.kt`, `Theme.kt`, `Type.kt`, `Components.kt`, `MediTrackApp.kt` (*floating pill dock*), `HomeScreen.kt`, `LogScreen.kt`, `ReminderScreen.kt`, `HistoryScreen.kt`, `DetailScreen.kt`, `LoginScreen.kt` | Mahasiswa memilih arah tema *Warm Wellness* (sage, krem hangat, peach/amber) dan menyetujui hasil tampilan di perangkat |
| 2026-12-16 | Google Antigravity (Gemini) | Buat GitHub Release dengan APK unduhan UAS, buat tag UTS `v1.0.0-uts`, serta lengkapi `CHANGELOG.md`, `README.md`, `ARCHITECTURE.md`, `test-cases.md`, `CONTRIBUTIONS.md`, dan `AI_USAGE.md` | Memenuhi kelengkapan berkas pengumpulan UAS (Bagian 12–15 PDF) | Rilis GitHub `v2.0.0-uas` (`UAS_PemrogramanBergerak_HT-05_MediTrack.apk`), tag `v1.0.0-uts`, dan seluruh pembaruan berkas dokumentasi | Mahasiswa menyetujui pengecualian materi presentasi sesuai arahan dosen dan akan melengkapi identitas NIM & tabel uji manual |
