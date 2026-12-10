; Per-user installer for the ClipBridge tray app. Built by windows/build-installer.ps1, which
; passes PublishDir (the self-contained publish output) and OutputDir.

#ifndef PublishDir
  #error Pass /DPublishDir=<folder with ClipBridge.exe>
#endif
#ifndef OutputDir
  #error Pass /DOutputDir=<folder for the setup exe>
#endif

#define AppExe "ClipBridge.exe"
#define AppVersion GetVersionNumbersString(AddBackslash(PublishDir) + AppExe)

[Setup]
; Never change AppId: it is how updates find the existing installation.
AppId={{44F7DE6A-84CC-4D45-9F8A-336CC881752A}
AppName=ClipBridge
AppVersion={#AppVersion}
AppVerName=ClipBridge {#AppVersion}
AppPublisher=ClipBridge
VersionInfoVersion={#AppVersion}
; No admin rights: installs for the current user, like the app's settings and startup entry.
PrivilegesRequired=lowest
DefaultDirName={localappdata}\Programs\ClipBridge
DisableDirPage=yes
DisableProgramGroupPage=yes
DisableReadyPage=yes
; Windows 10 1809: the first version with DnsServiceRegister, used for mDNS.
MinVersion=10.0.17763
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
; Updating replaces ClipBridge.exe, so a running copy is closed first.
CloseApplications=force
RestartApplications=no
SetupIconFile={#SourcePath}..\src\ClipBridge.Desktop\Assets\ClipBridge.ico
UninstallDisplayIcon={app}\{#AppExe}
WizardStyle=modern
Compression=lzma2/max
SolidCompression=yes
OutputDir={#OutputDir}
OutputBaseFilename=ClipBridge-Setup

[Languages]
Name: "ptbr"; MessagesFile: "compiler:Languages\BrazilianPortuguese.isl"

[Tasks]
Name: "startup"; Description: "Iniciar o ClipBridge com o Windows"

[Files]
Source: "{#PublishDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs

[Icons]
Name: "{userprograms}\ClipBridge"; Filename: "{app}\{#AppExe}"

[Registry]
; The same value the tray menu's "Iniciar com o Windows" toggles.
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: string; ValueName: "ClipBridge"; ValueData: """{app}\{#AppExe}"""; Tasks: startup
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: none; ValueName: "ClipBridge"; Flags: uninsdeletevalue dontcreatekey

[Run]
; Also runs on silent installs, so an update leaves the app running.
Filename: "{app}\{#AppExe}"; Description: "Abrir o ClipBridge"; Flags: nowait postinstall

[UninstallRun]
Filename: "{sys}\taskkill.exe"; Parameters: "/im {#AppExe} /f"; Flags: runhidden; RunOnceId: "StopClipBridge"
