# Asif Payment Reader

Native Android Kotlin application (**Jetpack Compose + Material 3 + MVVM + Room + WorkManager**) designed to capture supported incoming mobile payment confirmation SMS messages on the owner's device, store them offline-first in Room, and synchronize them securely to the **ASIF'S METHOD** PHP/MySQL backend.

## Architecture Overview

- **UI Layer (`com.example.ui`)**: Jetpack Compose + Material 3 with a navy/black/white/subtle-blue visual design, `MainViewModel` (`StateFlow` + `collectAsStateWithLifecycle`), and Navigation Compose.
- **SMS Parser (`com.example.domain.parser`)**: Modular `PaymentSmsParser` with `SmsFormatRule` implementations for incoming payment confirmations (e.g., `You have received Tk 120.00 from 01773108169. Fee Tk 0.00. Balance Tk 120.00. TrxID DLF2V3B4AI at 15/12/2026 16:58`, plus Nagad, Rocket, Upay, Cash In, and Merchant Payment variants). Strictly ignores OTPs, PINs, outgoing transfers, and failed/reversed alerts.
- **Local Database (`com.example.data.local`)**: Room Database (`asif_payment_reader.db`) with unique `trxId` index constraint, minor-unit integer amounts (`amountMinorUnits`), and sync states (`NEW`, `QUEUED`, `SYNCING`, `SYNCED`, `DUPLICATE`, `REJECTED`, `ERROR`).
- **Security (`com.example.data.security`)**:
  - HTTPS-only URL validation (`UrlValidator`).
  - Device API Key encrypted with **AES-256-GCM** inside `AndroidKeyStore` (`AndroidKeystoreCredentialCipher`).
  - Masked key display after saving; keys are excluded from Android Auto Backup and JSON transaction backups.
- **API Integration Layer (`com.example.data.remote`)**:
  - Isolated in `ApiEndpointConfig`, `ApiResponseModels`, `AsifsMethodApiService`, `ApiClient`, `DeviceConnectionRepository`, and `TransactionSyncRepository`.
  - **API Spec Status**: Currently marked `AWAITING_FINAL_API_SPEC`. Once the final ASIF'S METHOD PHP/MySQL REST API documentation is available, update only `ApiEndpointConfig` and DTO field mappings in `ApiResponseModels.kt` without changing the SMS parser, Room DB, or UI.
- **Background Sync (`com.example.worker`, `com.example.receiver`, `com.example.service`)**:
  - `SyncWorker` (`WorkManager`) with `NetworkType.CONNECTED` constraints and exponential backoff.
  - `SmsPaymentReceiver` (`RECEIVE_SMS` only — never `READ_SMS` or broad SMS upload).
  - Optional `PaymentMonitorService` (`dataSync` foreground service) and `BootCompletedReceiver`.
- **Backup & Restore (`com.example.data.backup`)**:
  - Transaction-only JSON export/import using Android Storage Access Framework (no storage permissions required), schema version `1`, and duplicate `trxId` prevention.

## Build Instructions

### Local Gradle Build

```bash
./gradlew assembleDebug
```

Run JVM & Robolectric unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

### GitHub Actions CI

The workflow at `.github/workflows/android-build.yml` checks out the repository, sets up JDK 17 and Gradle, builds `assembleDebug`, verifies the generated APK exists, and uploads it as a build artifact.
