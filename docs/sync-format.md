# Format Sinkronisasi Vaultline (`TDSY`)

Modul `:core:sync` (`core/sync/src/main/kotlin/vaultline/sync/SyncEngine.kt`) menangani pertukaran katalog lintas perangkat melalui channel indeks Telegram tanpa server pusat.

## 1. Amplop Biner `TDSY`
Setiap payload snapshot atau delta dikemas dengan header big-endian 16 byte diikuti payload terkompresi gzip:

| Offset | Ukuran | Field | Nilai / Keterangan |
| :--- | :--- | :--- | :--- |
| 0 | 4 byte | Magic | ASCII `TDSY` |
| 4 | 2 byte | `FORMAT_VERSION` | `1` |
| 6 | 2 byte | `flags` | Bit `1` menandakan payload dikompresi gzip |
| 8 | 8 byte | `declaredLen` | Panjang data JSONL asli dalam byte |
| 16 | N byte | Body | Aliran JSONL (`gzip` jika flag aktif) |

Perlindungan penerimaan di `SyncWireFormat.unwrapPayload`:
- Validasi hash `SHA-256` dengan pembandingan waktu konstan (`MessageDigest.isEqual`) sebelum dekompresi.
- Batas keras ukuran terdekompresi: `1 GiB` (`MAX_DECOMPRESSED_BYTES`).
- Batas rasio kompresi: `200x` (`MAX_RATIO`) untuk mencegah zip-bomb.

## 2. Format Caption Pesan Indeks
- **Snapshot penuh:**
  `#td-snap-v1 dev=<devId> lamport=<lamport> covers=<coversMsgId> seq=<seq>/<total> sha256=<sha256>`
- **Delta operasi:**
  `#td-delta-v1 dev=<devId> from=<fromLamport> to=<toLamport> ops=<ops> sha256=<sha256>`

## 3. Resolusi Konflik Deterministik (`DeterministicMerger` + `V005`)
Setiap operasi `SyncOp` membawa `opId`, `deviceId`, `lamportTs`, `kind`, dan `targetId`. Resolusi memakai **Last-Writer-Wins per kelompok field** dengan pembanding pasangan `(lamportTs, deviceId)`:
- `name` dan `parentId` (`lamport_meta`, `device_meta`)
- `status` (`lamport_status`, `device_status`)
- `bookmarked` (`lamport_bookmark`, `device_bookmark`)
- `viewPositionMs` dan `viewDurationMs` (`lamport_view`, `device_view`)

Aturan tambahan:
- **Tombstone permanen:** Penghapusan permanen (`purge`) mencatat `targetId` ke himpunan tombstone agar operasi rename/pindah lama tidak menghidupkan kembali item yang sudah dihapus.
- **Konvergensi:** Urutan replay acak menghasilkan status akhir yang sama selama seluruh operasi dan tombstone diterima.
- **Sanitasi nama:** Nama file yang diterima divalidasi melalui `FileNames` untuk mencegah path traversal.
