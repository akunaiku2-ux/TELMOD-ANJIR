# Vaultline

Vaultline is a Kotlin and Jetpack Compose Android application for managing Telegram cloud storage. It combines a clean-room MTProto 2.0 implementation, an offline-first SQLite catalog, import tools, and direct file streaming in an arm64-v8a package prepared for 16 KB page sizes.

## Features

- Telegram MTProto 2.0 client at TL Layer 237
- Read-only-first write gate for Telegram account operations
- Multi-account and bot-pool management
- HTTP, HTTPS, tracker-based BitTorrent, and Telegram transfer support
- Offline imports from `teldrive v2.0.21` SQL and CSV or JSONL data
- Direct read-only PostgreSQL and Neon import
- Media, image, PDF, text, archive, and Office document previews
- Gallery, trash, backup, sync, channel scanning, and SAF document browsing
- English and Bahasa Indonesia interface resources
- Android Keystore and Google Tink based secret sealing

## Platform requirements

| Requirement | Version or target |
| --- | --- |
| Android minimum SDK | API 26 |
| Android target and compile SDK | API 37 |
| CPU ABI | `arm64-v8a` |
| JDK | 21 |
| Gradle Wrapper | 9.3.1 |
| Android build tools | 37.0.0 |
| Application version | 1.0.5, version code 6 |

The app does not require Firebase or analytics. Telegram credentials are managed directly by the app through Android Keystore.

## Build locally

Install JDK 21 and Android SDK 37 with the `platform-tools` and `build-tools;37.0.0` packages. A Gradle task can then build the complete project.

```bash
./gradlew test
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The debug build uses the repository's temporary `debug.keystore` configuration.

## Release build

Set all three signing variables, keeping the key stored under the `upload` alias:

```bash
export KEYSTORE_PATH=/absolute/path/to/upload.jks
export STORE_PASSWORD='your-store-password'
export KEY_PASSWORD='your-key-password'
```

Build the signed release APK with:

```bash
./gradlew :app:assembleRelease
```

If no `KEYSTORE_PATH` is set, the Gradle configuration falls back to `my-upload-key.jks` in the repository root. The release build requires that file or valid environment variables.

## Automated releases

The `.github/workflows/release-apk.yml` workflow builds debug or release APKs, verifies APK signatures, generates checksums, uploads workflow artifacts, and can create or update a GitHub Release.

Push a `v*` tag to start the release workflow:

```bash
git tag -a v1.0.5 -m "Release Vaultline v1.0.5"
git push origin v1.0.5
```

The repository helper provides the same flow with added checks:

```bash
./scripts/trigger-release.sh 1.0.5 origin
```

The helper adds the `v` prefix automatically, rejects dirty worktrees and existing tags, pushes the current branch and tag, and starts the workflow.

Configure these GitHub Actions secrets for a stable release key:

- `KEYSTORE_BASE64`
- `STORE_PASSWORD`
- `KEY_PASSWORD`

The keystore must contain an alias named `upload`. If all signing secrets are omitted, the workflow generates and uses a temporary keystore and identifies that temporary signing mode in the release notes.

## Project structure

```text
app/                     Android application and Jetpack Compose UI
core/model/              Domain models and shared errors
core/tl/                 Telegram TL definitions
core/mtproto/            MTProto framing and cryptographic primitives
core/client/             Telegram client and proxy support
core/db/                 Room-independent SQLite database and migrations
core/importer/           SQL, CSV, JSONL, and PostgreSQL import
core/engine/             Account and drive operations
core/transfer/           Transfer hashing and scheduling
core/botpool/            Bot pool coordination
core/downloader-http/    Segmented HTTP download support
core/downloader-bt/      Tracker and peer-wire BitTorrent support
core/sync/               Synchronization engine
core/stream/             Range streaming and HTTP range responses
core/tl-codegen/         TL code generation tooling
docs/                    Specifications, decisions, audits, and format documentation
scripts/                 Repository automation
```

## Verification

The repository includes JVM unit tests and Android Robolectric test coverage for core modules and application behavior.

Run the available verification tasks locally:

```bash
./gradlew test
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
```

Live Telegram operations, Telegram credentials, real PostgreSQL or Neon connections, external trackers, physical-device biometric flows, and OEM-specific behavior require separate runtime credentials or hardware.

## Documentation

- [Architecture and specification](docs/SPEC.md)
- [Developer progress](docs/PROGRESS.md)
- [Decisions and verification status](docs/DECISIONS.md)
- [Gap and parity audit](docs/GAP-AUDIT.md)
- [Security notes](docs/security.md)
- [Sync format](docs/sync-format.md)
- [Teldrive importer format](docs/teldrive-import.md)

## License

Vaultline is licensed under the Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

## Data safety

Telegram is not a guaranteed backup service. Keep an independent secondary copy of irreplaceable data.
