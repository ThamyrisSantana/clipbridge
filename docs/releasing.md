# Releasing

1. Bump `<Version>` in `windows/src/ClipBridge.Desktop/ClipBridge.Desktop.csproj` and
   `versionCode` / `versionName` in `android/app/build.gradle.kts`.
2. Build the Windows installer (needs Inno Setup 6:
   `winget install JRSoftware.InnoSetup --scope user`):

   ```powershell
   powershell -ExecutionPolicy Bypass -File windows/build-installer.ps1
   ```

   The output is `windows/artifacts/ClipBridge-Setup.exe`: a self-contained, single-file
   .NET publish wrapped in a per-user installer, so users need neither admin rights nor a .NET
   runtime.
3. Build the signed APK:

   ```powershell
   cd android; ./gradlew assembleRelease
   ```

   The output is `android/app/build/outputs/apk/release/app-release.apk`. Signing reads these
   entries from `~/.gradle/gradle.properties`, never from the repository:

   ```properties
   clipbridge.signing.storeFile=C:/Users/<you>/.clipbridge/release.jks
   clipbridge.signing.password=<password>
   clipbridge.signing.keyAlias=clipbridge
   ```

   Without them `assembleRelease` produces an unsigned APK. Keep a backup of the keystore and its
   password: Android only installs updates signed with the same key.
4. Create a GitHub release with both files, the APK renamed to `ClipBridge.apk`.
