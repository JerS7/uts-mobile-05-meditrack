# Kontribusi Kelompok 05 (HT-05) — MediTrack

Diperbarui **16 Desember 2026** berdasarkan riwayat Git lokal sampai commit `685357b` (`v2.0.0-uas`). Penggunaan bantuan AI dicatat secara transparan di [AI_USAGE.md](AI_USAGE.md).

---

## 1. Identitas Anggota Kelompok

| Akun Git | Nama Lengkap | NIM | Peran Utama |
| --- | --- | --- | --- |
| `JerS7` | Jeremia *(lengkapi nama lengkap)* | *(lengkapi NIM)* | Arsitektur Room/DAO, navigasi, logika pengingat & alarm, autentikasi, desain UI |
| `Heka` | Yoga *(lengkapi nama lengkap)* | *(lengkapi NIM)* | Wireframe, formulir pencatatan, pilihan status/reset, empty state, pengujian manual |

> **Catatan sebelum pengumpulan**: Lengkapi kolom **Nama Lengkap** dan **NIM** masing-masing anggota di atas.

---

## 2. Pembagian Tugas (Sesuai Bagian 10 Pedoman UAS)

| Komponen | Jeremia (`JerS7`) | Yoga (`Heka`) | Bersama |
| --- | --- | --- | --- |
| Evaluasi UTS | | | Wajib |
| Wireframe dan navigasi | | | Wajib |
| Entity, DAO, dan Room (`v1 → v4`) | Utama | Review | |
| Antarmuka Compose (*Warm Wellness*) | Utama | Review | |
| Form tambah/ubah & validasi | Review | Utama | |
| Daftar, Detail, & Riwayat | Utama | Review | |
| Pencarian, filter, & ringkasan | | | Wajib |
| Pengujian dan dokumentasi | | | Wajib |
| Presentasi / defense individual | Wajib | Wajib | |

---

## 3. Bukti Riwayat Commit Git

Total riwayat repository saat ini: **21 commit** (`JerS7`: 14 commit, `Heka`: 7 commit), dengan tag baseline UTS **`v1.0.0-uts`** pada commit `d30c464` dan rilis UAS **`v2.0.0-uas`** pada commit `685357b`.

| Akun | Area Kontribusi Berdasarkan Commit | Contoh Hash Commit |
| --- | --- | --- |
| `JerS7` | Inisialisasi proyek, layout/theme, model & state, data dinamis, Room database & migrasi v1–v4, navigasi 5 layar, DetailScreen, pencarian/filter query Room, penilaian ketepatan ±10 menit, pengingat fleksibel & alarm berdering, Login Google & Email lokal, redesign *Warm Wellness* | `d43be67`, `dff7cbb`, `dbe925b`, `05aa3e0`, `9dd93d3`, `fbec68b`, `5b6f18f`, `8f421e0`, `22fead2`, `685357b` |
| `Heka` | Wireframe antarmuka, formulir pencatatan obat, pilihan status & tombol Reset, tampilan empty state riwayat, dan pengujian manual aplikasi | `2d10d47`, `003071d`, `6d2f2bb`, `6bd8880`, `81d230f`, `6fd5e0a`, `6a8db1a` |

---

## 4. Pemahaman Bersama untuk Defense

Kedua anggota memahami dan siap menjelaskan maupun memodifikasi secara langsung (*live modification*):
1. Struktur `MedicationEntity`, `MedicationReminder`, `MedicationDao` (termasuk `observeFiltered`, `observeCounts`, `observeById`, `hasRecordForSchedule`), dan migrasi Room v1→v4.
2. Alur `Navigation Compose` (`home`, `form?id={id}`, `pengingat`, `riwayat`, `detail/{id}`) serta pengelolaan sesi Login di `MainActivity` dan `UserSessionManager`.
3. Validasi form (`MedicationFormState`), evaluasi ketepatan jadwal ±10 menit (`ScheduleJudgment`), serta penjadwalan alarm fleksibel (`nextReminderTime` & `ReminderManager`).
