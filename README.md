# Health Connect Inspector

A read-only Android developer tool for inspecting real Health Connect data, SDK behavior, raw record fields, and metadata directly on-device.

## Screenshots

| Home | Permissions | Record catalog | Record list | Dark theme |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="165" alt="Home screen"> | <img src="docs/screenshots/permissions.png" width="165" alt="Permissions screen"> | <img src="docs/screenshots/catalog.png" width="165" alt="Record catalog screen"> | <img src="docs/screenshots/record-list.png" width="165" alt="Record list screen with expanded field tree"> | <img src="docs/screenshots/record-list-dark.png" width="165" alt="Record list screen in dark theme"> |

## Features

- **Home**: Inspect Health Connect SDK status, provider package/version info (with one-tap copy when a standalone provider APK is installed), and granted permission count.
- **Permissions**: View and request READ permissions across all Health Connect Record types, plus historical data (`READ_HEALTH_DATA_HISTORY`) and background read (`READ_HEALTH_DATA_IN_BACKGROUND`) permissions.
- **Record catalog**: Browse all 41 Record types by category and run sequential probes to see data availability, latest timestamps, and data origins (`MindfulnessSession` is marked as experimental in `connect-client` 1.1.0).
- **Record list**: Inspect raw records by type with time-range and origin filters, showing all properties and `Metadata` (`dataOrigin`, `device`, `recordingMethod`, etc.) as an expandable field tree.
- **Copy & Export**:
  - **Clipboard copy**: Copy provider info on Home, long-press a Record type card on Catalog to copy its probe summary, or in Record list copy a record as JSON (card icon), tap any field in the expanded tree to copy its value/subtree, or use **Copy as text** for the entire tree. Health data copies set `EXTRA_IS_SENSITIVE` on Android 13+ and cap payload size at 256 KiB.
  - **JSON / CSV export**: From the top-bar export menu on Catalog or Record list, export probe results or currently visible records as JSON or RFC 4180 CSV — either **Save** via Storage Access Framework (`hc-<type>-yyyyMMdd-HHmmss.<ext>`) or **Share** to another app via `FileProvider`.
- Material 3 UI with English (default) and Japanese localization, plus light and dark themes.

> Read-only by design: this app never writes to or modifies Health Connect data, and never transmits health data to any external server unless you explicitly copy, save, or share it.

## Requirements

### Device
- Android 10 (API 29) or higher (`minSdk = 29`, `targetSdk = 36`)
- Health Connect (`androidx.health.connect:connect-client` 1.1.0; built into Android 14+, requires the Health Connect app on Android 10–13)

### Build
- JDK 21 (configured via `gradle/gradle-daemon-jvm.properties`)
- Android SDK 37 (`compileSdk = 37`)

## Build & Test

```bash
./gradlew test
./gradlew lint
./gradlew assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## License

Licensed under the [Apache License, Version 2.0](LICENSE).

---

*Health Connect is a trademark of Google LLC. This is an independent developer tool and is not affiliated with or endorsed by Google.*
