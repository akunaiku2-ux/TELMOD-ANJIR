# Vaultline

Serverless Android (`arm64-v8a`, 16 KB page-size ready) Telegram cloud drive built in 100% Kotlin native with Jetpack Compose Material 3 and a clean-room sans-IO MTProto 2.0 stack (TL Layer 237).

## Key Guarantees
- **Serverless & Zero Telemetry:** No external backend, PostgreSQL runtime dependency, Firebase, or analytics. Outbound traffic targets only Telegram data centers, user-configured proxies, and optional SNTP.
- **Read-Only First:** Launches with `read_only_mode = true`. `WriteGate` blocks write and unknown constructors before serialization reaches the socket. Unlocking requires a passing sample verification within 7 days for the same DB SHA-256 and typing `BUKA TULIS` (except empty catalogs).
- **Offline `teldrive v2.0.21` Importer:** Streams `pg_dump --data-only` (`COPY`/`INSERT`) and CSV/JSONL into a staging SQLite DB with exact row/byte reconciliation and rejects `encrypted = true` rows.
- **Clean-Room Apache-2.0:** Uses only audited primitives (JCA, Bouncy Castle, Google Tink XChaCha20-Poly1305) without TDLib or third-party Telegram client libraries.
- **Bilingual UI:** 100% English (`values/strings.xml`) and Bahasa Indonesia (`values-in/strings.xml`) resource parity.

## Honest Verification Status
- Live Telegram DC login, OTP, SRP 2FA, QR login, remote `upload.getFile` streaming, and multi-bot uploads require valid user API credentials and an authenticated session — marked `UNVERIFIED` in `docs/DECISIONS.md`.
- Physical `arm64-v8a` device / OEM battery-policy checks and SAF `DocumentsProvider` behavior are `NOT VERIFIED ON DEVICE` in this headless build environment.

## Disclaimer
Telegram is not a guaranteed backup service. Always keep an independent secondary copy of irreplaceable data.
