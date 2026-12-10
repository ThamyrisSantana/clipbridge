# ClipBridge

Shared clipboard between an Android phone and a Windows PC, over the local network. Syncs text
and images (PNG or JPEG, up to 10 MiB).

- Copy on the PC → paste on the phone. Automatic.
- Copy on the phone → paste on the PC. One tap on the Quick Settings tile or via the share
  menu, or automatic after a one-time ADB grant (see below).
- End-to-end on your Wi-Fi: TLS with a pinned certificate, no cloud, no account.

| Folder | What | Stack |
|--------|------|-------|
| [`windows/`](windows) | Tray app and server | .NET 10, WinForms, Kestrel WebSockets |
| [`android/`](android) | Phone app | Kotlin, Jetpack Compose, OkHttp |
| [`docs/protocol.md`](docs/protocol.md) | Wire protocol | |

## Getting started

Download both files from the latest release.

### PC

Run `ClipBridge-Setup.exe`. It needs no admin rights and no .NET runtime, installs to
`%LOCALAPPDATA%\Programs\ClipBridge`, adds a Start menu shortcut and, unless unticked, starts
ClipBridge with Windows. Run a newer setup to update; the pairing is kept. Uninstall from
Windows Settings → Apps.

Windows SmartScreen may warn that the setup is from an unknown publisher, since it is not
code-signed: choose **Mais informações → Executar assim mesmo**. On first run Windows Firewall
asks to allow the app on private networks: allow it. Then open the tray icon →
**Parear celular** to show the QR code.

### Phone

Open `ClipBridge.apk` on the phone and allow installing apps from that source when Android asks.
Open ClipBridge, tap **Parear com o PC** and scan the QR code.

### Automatic phone → PC (optional)

Android 10+ only lets the focused app or the keyboard read the clipboard, but it logs a denial
every time another app copies while ClipBridge listens. With two grants ClipBridge watches for
that log line and briefly opens an invisible window that reads the clipboard:

1. **Display over other apps**: the app's home screen links to the setting.
2. **Read system logs**: only over USB, once (Android 13+ may also ask on the phone):

   ```powershell
   adb shell pm grant dev.clipbridge android.permission.READ_LOGS
   ```

The app's home screen shows which grants are active. Without them, the Quick Settings tile, the
share menu and the app shortcut still send with one tap.

## Development

```powershell
dotnet run --project windows/src/ClipBridge.Desktop
dotnet test windows
cd android; ./gradlew testDebugUnitTest lintDebug
```

To install a local build on this PC, or update it: `windows/build-installer.ps1 -Install`.

## Releasing

1. Bump `<Version>` in `windows/src/ClipBridge.Desktop/ClipBridge.Desktop.csproj` and
   `versionCode` / `versionName` in `android/app/build.gradle.kts`.
2. Build the installer (needs Inno Setup 6: `winget install JRSoftware.InnoSetup --scope user`):

   ```powershell
   powershell -ExecutionPolicy Bypass -File windows/build-installer.ps1
   ```

   The output is `windows/artifacts/ClipBridge-Setup.exe`.
3. Build the signed APK with `cd android; ./gradlew assembleRelease`. The output is
   `android/app/build/outputs/apk/release/app-release.apk`. Signing reads these entries from
   `~/.gradle/gradle.properties`, never from the repository:

   ```properties
   clipbridge.signing.storeFile=C:/Users/<you>/.clipbridge/release.jks
   clipbridge.signing.password=<password>
   clipbridge.signing.keyAlias=clipbridge
   ```

   Keep a backup of the keystore and its password: Android only installs updates signed with the
   same key.
4. Create a GitHub release with both files, the APK renamed to `ClipBridge.apk`.
