#Requires -Version 5.1
<#
.SYNOPSIS
    Builds the ClipBridge installer, windows/artifacts/ClipBridge-Setup.exe.

.DESCRIPTION
    Publishes a self-contained ClipBridge.exe, so users need no .NET runtime, and packs it with
    Inno Setup 6. Needs the .NET 10 SDK and Inno Setup 6
    (winget install JRSoftware.InnoSetup --scope user).

.PARAMETER Install
    Also runs the installer silently: installs or updates ClipBridge on this PC and starts it.
    Pairing and settings live in %APPDATA%\ClipBridge and are kept.
#>
[CmdletBinding()]
param(
    [switch] $Install
)

$ErrorActionPreference = 'Stop'

$artifacts = Join-Path $PSScriptRoot 'artifacts'
$publishDir = Join-Path $artifacts 'publish'
$project = Join-Path $PSScriptRoot 'src\ClipBridge.Desktop\ClipBridge.Desktop.csproj'
$script = Join-Path $PSScriptRoot 'installer\ClipBridge.iss'

$iscc = @(
    (Join-Path $env:LOCALAPPDATA 'Programs\Inno Setup 6\ISCC.exe'),
    (Join-Path ${env:ProgramFiles(x86)} 'Inno Setup 6\ISCC.exe')
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $iscc) {
    throw 'Inno Setup 6 not found. Install it with: winget install JRSoftware.InnoSetup --scope user'
}

if (Test-Path $publishDir) {
    Remove-Item -Path $publishDir -Recurse -Force
}

dotnet publish $project --configuration Release --runtime win-x64 --self-contained true `
    -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -p:DebugType=none `
    --output $publishDir
if ($LASTEXITCODE -ne 0) {
    throw "dotnet publish failed with exit code $LASTEXITCODE."
}

& $iscc /Q "/DPublishDir=$publishDir" "/DOutputDir=$artifacts" $script
if ($LASTEXITCODE -ne 0) {
    throw "Inno Setup failed with exit code $LASTEXITCODE."
}

$setup = Join-Path $artifacts 'ClipBridge-Setup.exe'
Write-Host "Built $setup"

if ($Install) {
    # Not Start-Process -Wait: it also waits for the ClipBridge the installer starts at the end.
    $process = Start-Process -FilePath $setup -ArgumentList '/SILENT', '/SUPPRESSMSGBOXES' -PassThru
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) {
        throw "The installer failed with exit code $($process.ExitCode)."
    }
    Write-Host 'Installed and started ClipBridge.'
}
