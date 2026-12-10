using System.Security.Cryptography;

namespace ClipBridge.Desktop.Storage;

/// <summary>Small files in %APPDATA%\ClipBridge, encrypted with DPAPI for the current Windows user.</summary>
internal sealed class ProtectedStore(string folder)
{
    public static ProtectedStore ForCurrentUser() =>
        new(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "ClipBridge"));

    /// <summary>
    /// Returns the file's contents, or null when it is missing or cannot be decrypted (for example,
    /// copied from another Windows account); the caller then starts over, which means pairing again.
    /// </summary>
    public byte[]? Read(string name)
    {
        var path = Path.Combine(folder, name);
        if (!File.Exists(path))
        {
            return null;
        }

        try
        {
            return ProtectedData.Unprotect(File.ReadAllBytes(path), null, DataProtectionScope.CurrentUser);
        }
        catch (CryptographicException)
        {
            return null;
        }
    }

    /// <summary>Writes through a temporary file, so a crash never leaves a half-written file.</summary>
    public void Write(string name, byte[] data)
    {
        Directory.CreateDirectory(folder);
        var path = Path.Combine(folder, name);
        var temporary = path + ".tmp";
        File.WriteAllBytes(temporary, ProtectedData.Protect(data, null, DataProtectionScope.CurrentUser));
        File.Move(temporary, path, overwrite: true);
    }
}
