# AppLock AI Agent Guidelines

## Architecture Overview
AppLock is an Android app that locks selected apps behind a PIN. Key components:
- **MainActivity**: Entry point handling permissions and routing
- **PinSetupActivity**: PIN creation/verification
- **AppSelectionActivity**: App selection UI with system app toggle
- **UnlockActivity**: PIN entry screen for locked apps
- **FileLockActivity**: File encryption/vault UI
- **AppLockerService**: Foreground service monitoring app launches every 500ms
- **PreferenceManager**: SharedPreferences wrapper for PIN hash and locked apps
- **FileEncryptionManager**: File encryption using Android KeyStore with AES-GCM

Data flows: MainActivity → permissions check → PIN setup → app selection → start service → monitor launches → show unlock screen. File locking available via FileLockActivity.

## Key Patterns
- **Storage**: Use `PreferenceManager` for all data; PINs hashed with SHA-256, locked apps as `Set<String>` of package names
- **File Encryption**: `FileEncryptionManager` uses Android KeyStore with AES-256-GCM; files stored in `context.filesDir/vault/`; IV prepended to ciphertext
- **UI**: Jetpack Compose with `ComponentActivity.setContent()`; theme via `AppLockTheme`
- **Permissions**: Check in `MainActivity.onResume()`; usage stats via `AppOpsManager`, overlay via `Settings.canDrawOverlays()`, media access via runtime permissions
- **Service**: Foreground service with notification; monitor using `UsageStatsManager.queryUsageStats()` or fallback to `ActivityManager.getRunningTasks()`; 30-second unlock grace period for re-accessing app
- **Logging**: `android.util.Log.d()`/`Log.e()` with tag matching class name
- **Package Structure**: `com.example.applock.{data,service,ui}`; activities in `ui/`, data in `data/`, service in `service/`

## Build & Run
- **Build**: `./gradlew build` or `./gradlew assembleDebug`
- **Install**: `./gradlew installDebug` (requires device/emulator)
- **Test**: `./gradlew test` (unit tests) or `./gradlew connectedAndroidTest` (instrumented)
- **Dependencies**: Managed via `gradle/libs.versions.toml`; core: Compose BOM, lifecycle, security-crypto

## Development Workflow
- **Permissions**: Always test on device; usage access requires manual Settings grant; file access requires runtime permission checks and build version gating (READ_MEDIA_* for API 33+)
- **Service Lifecycle**: Start via `startService()` from activities; handles own foreground notification; runs as `FOREGROUND_SERVICE_DATA_SYNC`
- **App Filtering**: Only launcher apps shown; system apps toggleable; exclude own package `com.example.applock`
- **Unlock Timeout**: 30 seconds grace period after unlock; stored in `AppLockerService.Companion.UNLOCK_TIMEOUT`
- **Foreground App Detection**: First try `UsageStatsManager.queryUsageStats()` (requires usage access), fallback to `ActivityManager.getRunningTasks()`; detect launcher apps to reset unlock state
- **Error Handling**: Try-catch in service monitoring; log exceptions but don't crash; service handles missing ActivityManager gracefully

## Code Examples
- Add locked app: `preferenceManager.addLockedApp(packageName)`
- Check PIN: `preferenceManager.verifyPin(pin)`
- Start service: `startService(Intent(this, AppLockerService::class.java))`
- Load apps: `getInstalledApps(packageManager)` filters launcher activities
- Lock file: `fileEncryptionManager.lockFile(sourceFile)` stores in `context.filesDir/vault/`
- Signal unlock: `AppLockerService.setUnlockedApp(packageName)` grants 30-second grace period
- Check launcher: `isLauncherApp(packageName)` uses `Intent.ACTION_MAIN` + `CATEGORY_HOME`

Reference: `README.md` for detailed architecture diagram and troubleshooting.</content>
<parameter name="filePath">/Users/dev-ben/Documents/AppLock/AGENTS.md
