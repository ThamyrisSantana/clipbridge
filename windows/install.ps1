#Requires -Version 5.1
<#
.SYNOPSIS
    Builds ClipBridge and installs it for the current user.

.DESCRIPTION
    Publishes ClipBridge.exe to a fixed folder, adds a Start menu shortcut and starts it.
    Run it again to update. Pairing and settings live in %APPDATA%\ClipBridge and are kept.
    Needs the .NET 10 SDK.
#>
[CmdletBinding()]
param(
    [string] $InstallDir = (Join-Path $env:LOCALAPPDATA 'Programs\ClipBridge')
)

$ErrorActionPreference = 'Stop'

$project = Join-Path $PSScriptRoot 'src\ClipBridge.Desktop\ClipBridge.Desktop.csproj'
$exe = Join-Path $InstallDir 'ClipBridge.exe'

# The installed copy holds its files open; stop it so they can be replaced.
Get-Process -Name ClipBridge -ErrorAction SilentlyContinue |
    Where-Object Path -eq $exe |
    ForEach-Object { $_.Kill(); $_.WaitForExit() }

if (Test-Path $InstallDir) {
    Remove-Item -Path (Join-Path $InstallDir '*') -Recurse -Force
}

dotnet publish $project --configuration Release --runtime win-x64 --self-contained false `
    -p:PublishSingleFile=true -p:DebugType=none --output $InstallDir
if ($LASTEXITCODE -ne 0) {
    throw "dotnet publish failed with exit code $LASTEXITCODE."
}

$shell = New-Object -ComObject WScript.Shell
$shortcut = $shell.CreateShortcut((Join-Path ([Environment]::GetFolderPath('Programs')) 'ClipBridge.lnk'))
$shortcut.TargetPath = $exe
$shortcut.WorkingDirectory = $InstallDir
$shortcut.Save()

# "Start with Windows" stores the path of the exe that enabled it; point it at this one.
$runKey = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run'
if ($null -ne (Get-ItemProperty -Path $runKey -Name ClipBridge -ErrorAction SilentlyContinue)) {
    Set-ItemProperty -Path $runKey -Name ClipBridge -Value "`"$exe`""
}

Write-Host "Installed to $InstallDir"

# Only one ClipBridge runs at a time, so a copy started elsewhere (e.g. dotnet run) must quit first.
if (Get-Process -Name ClipBridge -ErrorAction SilentlyContinue) {
    Write-Warning 'Another ClipBridge is running. Quit it from its tray menu, then open ClipBridge from the Start menu.'
}
else {
    Start-Process -FilePath $exe
}
