# ClipBridge

[![CI](https://github.com/ThamyrisSantana/clipbridge/actions/workflows/ci.yml/badge.svg)](https://github.com/ThamyrisSantana/clipbridge/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/ThamyrisSantana/clipbridge)](https://github.com/ThamyrisSantana/clipbridge/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

**Copy on your phone, paste on your PC, and the other way around.** ClipBridge keeps the
clipboard of an Android phone and a Windows PC in sync over your local network: text and images,
encrypted end to end, with no cloud and no account.

## Features

- **PC → phone, automatic.** Anything copied on Windows shows up on the phone's clipboard.
- **Phone → PC, one tap or automatic.** Send from a Quick Settings tile, the share menu or an app
  shortcut; with two one-time grants it also works automatically (see
  [Automatic phone → PC](#automatic-phone--pc-optional)).
- **Text and images.** PNG and JPEG up to 10 MiB, sent as raw bytes, not base64.
- **Private by design.** Traffic never leaves your Wi-Fi. TLS with a certificate pinned at
  pairing time, a bearer token compared in constant time, secrets encrypted at rest.
- **Zero-config networking.** Pair once by scanning a QR code; after that the phone finds the PC
  over mDNS even when its IP changes, and reconnects on its own.
- **Native look.** A macOS-inspired tray menu and pairing window on Windows; Jetpack Compose with
  light and dark themes on Android.

## How it works

```mermaid
flowchart LR
    subgraph PC["Windows PC (.NET 10)"]
        WC[Clipboard listener] <--> S[Kestrel WebSocket server]
        M[mDNS advertiser]
    end
    subgraph Phone["Android phone (Kotlin)"]
        AC[Clipboard reader / writer] <--> FS[Foreground sync service]
        L[mDNS resolver]
    end
    L -. finds PC .-> M
    FS <== "wss:// · pinned TLS · bearer token" ==> S
```

1. **Pairing.** The PC shows a QR code with its certificate fingerprint, a random token and its
   addresses. Scanning it is the whole trust ceremony: the phone pins the certificate and keeps
   the token.
2. **Discovery.** The PC advertises itself over DNS-SD; the phone resolves that exact instance and
   falls back to the addresses from the QR code.
3. **Sync.** Both sides watch their clipboard and send changes over one long-lived WebSocket.
   Text travels as JSON, images as binary frames recognized by their file signature.
4. **No echo loops.** Each side remembers a fingerprint (the text, or a SHA-256 of the image) of
   what it just received, so writing a remote clip to the local clipboard never bounces it back.

The full wire format is in [`docs/protocol.md`](docs/protocol.md).

## Engineering highlights

- **One protocol, two implementations, mirrored tests.** The message model, codec and echo guard
  exist in C# and Kotlin with the same shape (`ClipboardContent` is text or an image, each with
  `isSyncable()` and `fingerprint()`), and both test suites cover the same cases.
- **Security without a certificate authority.** Each PC generates its own self-signed
  certificate, trusted only through the SHA-256 pin from the QR code, so there is nothing to
  spoof on the network and nothing to install. Tokens are compared with
  `CryptographicOperations.FixedTimeEquals`, and the PC keeps its certificate and pairing
  encrypted with Windows DPAPI.
- **Working within Android 10+ limits.** Android only lets the focused app read the clipboard.
  ClipBridge offers one-tap sending that respects that rule, and an opt-in automatic mode that
  reacts to the system's clipboard-denial log line by briefly opening an invisible activity.
- **Resilient connection.** Exponential backoff (1 s to 30 s), WebSocket pings, a new phone
  connection replacing the old one, and a `connectedDevice` foreground service so Android does
  not kill the sync.
- **Strict builds.** The .NET projects treat warnings as errors with the latest recommended
  analyzers; Android runs lint. CI builds and tests both apps on every push and pull request.
- **Real distribution.** A self-contained, per-user Windows installer (no admin rights, no .NET
  runtime) and a signed, R8-minified release APK whose key never touches the repository.

## Tech stack

| | Windows | Android |
|---|---|---|
| Language | C# (.NET 10) | Kotlin 2.4 |
| UI | WinForms, custom-drawn | Jetpack Compose, Material 3 |
| Networking | Kestrel WebSockets, mDNS | OkHttp WebSockets, `NsdManager` |
| Concurrency | `async` / `await` | Coroutines, `Flow` |
| Storage | DPAPI-encrypted files | DataStore |
| Tests | xUnit | JUnit, `kotlinx-coroutines-test` |
| Packaging | Inno Setup | Gradle, R8 |

## Project structure

```
clipbridge/
├── windows/
│   ├── src/ClipBridge.Core/       # Platform-free protocol, pairing, security, echo guard
│   ├── src/ClipBridge.Desktop/    # Tray app: server, mDNS, clipboard, storage, UI
│   ├── tests/                     # Unit tests (Core) and integration tests (real TLS server)
│   ├── installer/                 # Inno Setup script
│   └── build-installer.ps1        # Publish and package
├── android/app/src/main/kotlin/dev/clipbridge/
│   ├── protocol/                  # Messages and codec, mirroring ClipBridge.Core
│   ├── sync/                      # SyncEngine (connect, reconnect, send) and echo guard
│   ├── net/                       # WebSocket client, certificate pinning, PC discovery
│   ├── clipboard/                 # Clipboard access, images, background watcher
│   ├── pairing/                   # QR payload parsing and storage
│   └── service/ send/ ui/         # Foreground service, send entry points, Compose UI
├── docs/
│   ├── protocol.md                # Wire protocol
│   └── releasing.md               # How to cut a release
└── .github/workflows/ci.yml
```

## Install

Download both files from the [latest release](https://github.com/ThamyrisSantana/clipbridge/releases/latest).
The interface is in Brazilian Portuguese.

**PC.** Run `ClipBridge-Setup.exe`. It needs no admin rights and no .NET runtime, adds a Start
menu shortcut and, unless unticked, starts ClipBridge with Windows. Since the setup is not
code-signed, SmartScreen may warn about an unknown publisher: choose
**Mais informações → Executar assim mesmo**. Allow the app on private networks when Windows
Firewall asks, then open the tray icon → **Parear celular**.

**Phone.** Open `ClipBridge.apk`, allow installing apps from that source, open ClipBridge, tap
**Parear com o PC** and scan the QR code.

### Automatic phone → PC (optional)

With these two grants ClipBridge sends what you copy on the phone without a tap:

1. **Display over other apps**: the app's home screen links to the setting.
2. **Read system logs**: granted once over USB (Android 13+ may also ask on the phone):

   ```powershell
   adb shell pm grant dev.clipbridge android.permission.READ_LOGS
   ```

The app's home screen shows which grants are active.

## Development

Requirements: .NET 10 SDK, JDK 17+ and the Android SDK (or Android Studio).

```powershell
dotnet run --project windows/src/ClipBridge.Desktop   # run the PC app
dotnet test windows                                   # PC tests
cd android; ./gradlew testDebugUnitTest lintDebug      # phone tests and lint
cd android; ./gradlew installDebug                     # install on a connected phone
```

### Tests

Unit tests cover the protocol, pairing and echo guard on both sides. Integration tests run the
real code against a real TLS WebSocket peer: on Windows, the server with a client that behaves
like the phone; on Android, `SyncEngine` and certificate pinning against a local server with a
self-signed certificate. They check that a wrong token or a different certificate is refused,
and that the connection recovers after it drops.

CI publishes a line-coverage summary on every run, with the HTML reports as artifacts. Locally:

```powershell
dotnet test windows --collect:"XPlat Code Coverage"         # Cobertura XML under TestResults/
cd android; ./gradlew createDebugUnitTestCoverageReport      # app/build/reports/coverage/
```

Code that only talks to the OS (clipboard, notifications, Compose screens, the tray UI) is
checked by hand rather than by unit tests.

### Install a local build

To install a local build of the PC app, or update it, run `windows/build-installer.ps1 -Install`.
To publish a new version, see [`docs/releasing.md`](docs/releasing.md).

## License

[MIT](LICENSE)
