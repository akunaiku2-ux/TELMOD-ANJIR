# Impor dan Migrasi dari Teldrive

Vaultline mendukung dua jalur impor katalog secara clean-room tanpa menyalin kode atau SQL dari repositori referensi: impor langsung **PostgreSQL/Neon TLS (read-only)** dan impor **berkas dump offline**.

## 1. Sumber yang Didukung
1. **Koneksi Langsung PostgreSQL / Neon (Read-Only TLS):**
   - Klien protokol kawat PostgreSQL v3.0 murni Kotlin di `:core:importer` (`PostgresDirectImporter`).
   - Mendukung SNI dan parameter `endpoint=...` untuk Neon.tech, serta autentikasi `SCRAM-SHA-256`, `MD5`, dan `CleartextPassword` di dalam terowongan TLS.
   - Connection string dan password tidak pernah ditulis ke disk, DataStore, SQLite, atau log (`Redactor.PG_URI`). Password `CharArray` dinolkan di blok `finally`.
2. **Berkas Cadangan Offline:**
   - `pg_dump --format=plain` (perintah `COPY ... FROM stdin` maupun `INSERT`).
   - Berkas CSV dan JSONL sesuai pemetaan kolom katalog.

Contoh perintah pembuatan dump di komputer atau Termux:
```bash
pg_dump --format=plain --no-owner --no-privileges --data-only \
  -t files -t channels -t users -t file_parts -t file_bookmarks -t file_view_states \
  "$DATABASE_URL" > teldrive_dump.sql
sha256sum teldrive_dump.sql
```

## 2. Pemetaan dan Normalisasi Data
- Seluruh file impor mempertahankan **`channel_id` asli** dari database sumber. Mengganti Channel Utama di pengaturan hanya memengaruhi unggahan baru dan tidak memindahkan atau menyembunyikan file lama.
- `part_no` berbasis 0 otomatis dinormalisasi menjadi `1..N` agar sesuai kendala `part_no > 0`.
- Item terenkripsi (`encrypted = true`) tidak didekripsi otomatis dan dilaporkan sebagai anomali pada `ImportReport`.
- Bagian file tanpa induk (`orphan parts`), duplikat, dan bagian tanpa `plain_size` dicatat eksplisit dalam laporan tanpa disamarkan.

## 3. Alur Verifikasi Setelah Impor
1. Periksa `ImportReport` (jumlah file, jumlah part, selisih ukuran dalam byte tanpa pembulatan).
2. Login ke akun Telegram dan pastikan akses ke seluruh channel penyimpanan sumber.
3. Jalankan **Lengkapi Ukuran File** (`backfillPartSizes`) bila terdapat part dengan `plain_size` kosong.
4. Jalankan **Cek Acak File** (verifikasi baca sampel read-only).
5. Mode tulis hanya dapat dibuka setelah pengguna mengetik frasa konfirmasi dan lulus verifikasi sampel dalam 7 hari terakhir.
