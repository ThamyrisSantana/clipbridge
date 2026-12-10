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

### PC

```powershell
powershell -ExecutionPolicy Bypass -File windows/install.ps1
```

This installs `ClipBridge.exe` to `%LOCALAPPDATA%\Programs\ClipBridge`, adds a Start menu shortcut
and starts it. Run it again to update; the pairing is kept. Turn on **Iniciar com o Windows** in the
tray menu to start it at sign-in.

On first run Windows Firewall asks to allow the app on private networks: allow it. Then open the
tray icon → **Parear celular** to show the QR code.

### Phone

```powershell
cd android
./gradlew installDebug
```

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
