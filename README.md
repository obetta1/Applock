# AppLock - Application Security Manager

A feature-rich Android application that allows users to lock their apps with a PIN to provide enhanced privacy and security.

## Features

✅ **PIN Protection** - Set up a secure PIN to protect your apps
✅ **App Selection** - Choose which apps to lock
✅ **Unlock Screen** - Beautiful PIN entry screen appears when locked apps are launched
✅ **System App Filter** - Toggle visibility of system apps in the selection list
✅ **Persistent Storage** - Locked apps and PIN settings persist across app restarts
✅ **Background Monitoring** - Service runs in background to detect and intercept locked app launches

## How It Works

1. **Initial Setup**: When you first launch AppLock, you'll be prompted to create a 4-digit PIN
2. **App Selection**: After PIN setup, select which apps you want to lock from the available list
3. **Lock Protection**: Whenever a locked app is clicked, the AppLock unlock screen appears
4. **PIN Entry**: Enter your PIN to unlock and access the app
5. **Persistent**: Your locked apps list and PIN persist across device restarts

## Architecture

### Components

- **MainActivity**: Entry point that checks PIN setup status and routes to appropriate screen
- **PinSetupActivity**: Handles initial PIN creation and confirmation
- **AppSelectionActivity**: Displays list of installed apps for user to select which to lock
- **UnlockActivity**: Displays when a locked app is launched, requires PIN to proceed
- **AppLockerService**: Background service that monitors foreground app and triggers unlock screen
- **PreferenceManager**: Manages PIN hash storage and locked apps list

### Data Flow

```
MainActivity
    ├─ Check PIN Setup
    ├─ If No → PinSetupActivity → AppSelectionActivity → Service Started
    └─ If Yes → AppSelectionActivity → Service Started
    
AppSelectionActivity
    ├─ Load installed apps
    ├─ Display app list with checkboxes
    └─ Store selected apps in SharedPreferences

AppLockerService (Running in background)
    ├─ Monitor foreground app every 500ms
    ├─ Check if app is in locked list
    └─ Launch UnlockActivity if locked

UnlockActivity
    ├─ Display lock icon & PIN entry field
    ├─ Verify PIN against stored hash
    └─ Launch app if correct, show error if wrong
```

## Permissions Used

- `PACKAGE_USAGE_STATS` - To monitor app usage and detect foreground apps (requires user permission)
- `REORDER_TASKS` - To manage app tasks
- `GET_TASKS` - To get current foreground app
- `FOREGROUND_SERVICE` - For background monitoring

## Security Features

- **PIN Hashing**: Pins are hashed using SHA-256, not stored in plain text
- **Shared Preferences**: Uses Android's SharedPreferences for secure storage
- **Package Filtering**: AppLock's own activities are excluded from locking
- **Foreground Service**: Runs as a persistent foreground service with notification

## Technical Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Storage**: Android SharedPreferences
- **Monitoring**: UsageStatsManager API
- **Min SDK**: API 24
- **Target SDK**: API 36

## Installation & Build

1. Clone the repository
2. Open in Android Studio
3. Sync Gradle dependencies
4. Build and run on an Android device/emulator

```bash
./gradlew build
./gradlew installDebug
```

## Setup Instructions

### First Time Setup
1. **Install AppLock** and open it
2. **Create PIN**: Set up a 4-digit PIN for unlocking apps
3. **Grant Permissions**: 
   - Go to Settings → Apps → AppLock → Permissions
   - Enable "Usage Access" permission
4. **Select Apps**: Choose which apps to lock from the list
5. **AppLock Active**: Service runs in background with notification

### Usage Access Permission
AppLock requires "Usage Access" permission to monitor which apps are running. Without this permission, the app locking feature will not work.

**To enable Usage Access:**
1. Open Settings
2. Go to Apps → AppLock → Permissions
3. Enable "Usage Access" or "Allow usage access"
4. Return to AppLock

## Usage

### First Launch
- Create a 4-digit PIN
- Confirm the PIN
- Grant Usage Access permission when prompted
- Select apps to lock from the list
- AppLock is now active

### Managing Locked Apps
- Open AppLock app
- Toggle checkboxes to add/remove apps from lock list
- Changes are saved automatically

### Unlocking Apps
- Try to open a locked app
- AppLock unlock screen appears
- Enter your PIN
- App launches if PIN is correct

## Troubleshooting

**Service not running?**
- Make sure AppLock has permission to access app usage statistics
- Check device settings → Apps → AppLock → Permissions → Usage Access
- Restart AppLock service by opening AppLock again

**PIN not working?**
- Ensure you're entering the exact 4-digit PIN you set up
- Try clearing app cache and setting up PIN again

**Apps not being locked?**
- Verify apps are checked in the AppSelectionActivity
- Ensure Usage Access permission is granted
- Restart AppLock service by opening AppLock again
- Check that app package names are correctly detected

**Permission issues?**
- Android may restrict Usage Access permission on some devices
- Try enabling "Don't kill app" or "Battery optimization" exceptions for AppLock
- Some OEM skins (Samsung, Xiaomi, etc.) may have additional restrictions

**Foreground Service Error?**
- If you get SecurityException about foreground service permissions, try:
  1. Uninstall and reinstall the app
  2. Make sure all permissions are granted
  3. Check that the app is not restricted by battery optimization

## License

This project is provided as-is for educational purposes.
# Applock
