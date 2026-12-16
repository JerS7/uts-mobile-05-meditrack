# Arsitektur, Alur Navigasi, dan Rancangan Database — MediTrack (HT-05)

Dokumen ini melengkapi wireframe ([wireframe.png](wireframe.png)) dengan alur navigasi antar-layar (`Navigation Compose`) dan rancangan struktur penyimpanan lokal (`Room Database` versi 4).

---

## 1. Alur Navigasi Aplikasi

Saat aplikasi dibuka (`MainActivity`), sesi pengguna dicek melalui `UserSessionManager` (tersimpan lokal di `SharedPreferences`). Jika belum masuk, pengguna diarahkan ke `LoginScreen`; setelah masuk (baik lewat Akun Google maupun Email lokal), `MediTrackApp` menampilkan `NavHost` dengan 4 tab utama pada *floating bottom navigation dock* serta rute `Detail` dan mode `Ubah`.

```mermaid
flowchart TD
    Start["MainActivity Launch"] --> AuthCheck{"Sesi lokal aktif?"}
    AuthCheck -- "Belum masuk" --> Login["LoginScreen\n(Email lokal / Masuk dengan Google)"]
    Login -- "Berhasil masuk" --> Home

    AuthCheck -- "Sudah masuk (Offline-ready)" --> Home["Beranda (route: home)\nRingkasan Hari ini/Semua, Linimasa, Akun"]
    Home -- "Ketuk Avatar Akun → Keluar" --> Login

    Home <--> Log["Catat / Ubah (route: form?id={id})\nForm tambah & ubah + evaluasi ±10 mnt"]
    Home <--> Reminders["Pengingat (route: pengingat)\nSekali / Harian / Hari tertentu + Alarm"]
    Home <--> History["Riwayat (route: riwayat)\nLazyColumn, Cari, Filter Status & Tanggal"]

    Home -- "Ketuk kartu catatan" --> Detail["Detail Catatan (route: detail/{id})\nSemua field, Ketepatan jadwal, Ubah, Hapus"]
    History -- "Ketuk kartu catatan" --> Detail

    Detail -- "Tombol Ubah" --> LogEdit["Form Ubah (route: form?id={id})\nMemuat data lama via DAO.find(id)"]
    LogEdit -- "Simpan Perubahan / Batal" --> Detail
    Detail -- "Hapus → Dialog Konfirmasi" --> History
    Reminders -- "Notifikasi Alarm → Ketuk badan notifikasi" --> Log
```

### Daftar Rute (`Routes` di `MediTrackApp.kt`)
- `home` → `HomeScreen` (start destination)
- `form?id={id}` → `LogScreen` (`id = null` untuk tambah baru; `id != null` untuk ubah catatan)
- `pengingat` → `ReminderScreen`
- `riwayat` → `HistoryScreen`
- `detail/{id}` → `DetailScreen` (mengamati perubahan langsung lewat `dao.observeById(id)`)

---

## 2. Rancangan Database Room (`meditrack.db`, Versi 4)

Seluruh data persisten disimpan dalam satu berkas SQLite yang dikelola oleh `MediTrackDatabase` (`exportSchema = true`, file skema di `app/schemas/com.example.meditrack.data.MediTrackDatabase/4.json`).

```mermaid
erDiagram
    MEDICATION_RECORDS {
        INTEGER sequence PK "Auto-generate"
        TEXT id UK "Unique Index (UUID / reminder-id-date)"
        TEXT date "yyyy-MM-dd (waktu lokal)"
        TEXT name "Nama atau alias obat (maks 60)"
        TEXT scheduledTime "Format 12 jam (08:00 AM)"
        TEXT actualTime "Nullable (null jika MISSED)"
        TEXT note "Catatan opsional (maks 160)"
        TEXT status "TAKEN atau MISSED"
    }

    REMINDERS {
        TEXT id PK "UUID"
        TEXT medicine "Nama obat/suplemen"
        INTEGER hour "0..23"
        INTEGER minute "0..59"
        INTEGER enabled "1 = aktif, 0 = nonaktif"
        TEXT repeatMode "ONCE / DAILY / WEEKLY"
        INTEGER daysMask "Bitmask 1..127 (Sen..Min)"
    }

    MEDICINES {
        TEXT name PK "Nama referensi lokal"
        TEXT aliases "Ejaan alternatif / Indonesia"
        TEXT source "Referensi publik WHO"
    }
```

### Ringkasan DAO & Query Utama
- **`MedicationDao`**:
  - `insert`, `update`, `save` (`@Transaction` upsert berdasarkan `id`), `delete(id)`
  - `observeRecords()` — `ORDER BY date DESC, sequence DESC`
  - `observeById(id)` & `find(id)` — pembacaan satu catatan berdasarkan ID untuk Detail dan Form Ubah
  - `observeFiltered(query, status, date)` — pencarian `LIKE '%' || :query || '%' ESCAPE '\'` + filter status & tanggal langsung di SQLite
  - `observeCounts(date)` — agregasi `COUNT(*)` untuk ringkasan Dashboard (*Hari ini* saat `date != null`, *Semua* saat `date == null`)
  - `hasRecordForSchedule(date, medicine, scheduledTime)` — mencegah alarm berbunyi bila dosis pada jadwal tersebut sudah dicatat hari ini
- **`ReminderDao`**: `observe`, `all`, `enabled`, `find`, `save` (`@Upsert`), `delete`.
- **`MedicineCatalogDao`**: `search(query)` (limit 5), `count()`.

### Riwayat Migrasi Skema
- **v1 → v2**: Menambah kolom `date`, unique index pada `id`, menyatukan tabel `medicines` dan `reminders` ke `meditrack.db`, serta mengimpor data dari berkas lama.
- **v2 → v3**: Mengembalikan nama dan catatan data contoh ke data simulasi (`Obat Simulasi A/B/C`) tanpa mengubah data pengguna.
- **v3 → v4**: Menambah kolom `repeatMode` (default migrasi `'DAILY'`) dan `daysMask` (default migrasi `127` / semua hari) pada tabel `reminders`.
