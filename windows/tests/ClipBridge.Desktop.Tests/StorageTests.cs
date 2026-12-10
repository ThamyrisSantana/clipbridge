using System.Text;
using ClipBridge.Desktop.Storage;

namespace ClipBridge.Desktop.Tests;

public sealed class StorageTests : IDisposable
{
    private readonly string _folder = Directory.CreateTempSubdirectory("clipbridge-tests-").FullName;

    public void Dispose() => Directory.Delete(_folder, recursive: true);

    private ProtectedStore Store() => new(_folder);

    [Fact]
    public void ProtectedStore_returns_null_for_a_missing_file()
    {
        Assert.Null(Store().Read("missing.bin"));
    }

    [Fact]
    public void ProtectedStore_round_trips_and_encrypts_on_disk()
    {
        var secret = Encoding.UTF8.GetBytes("pairing-token-value");

        Store().Write("secret.bin", secret);

        Assert.Equal(secret, Store().Read("secret.bin"));
        var onDisk = File.ReadAllBytes(Path.Combine(_folder, "secret.bin"));
        Assert.DoesNotContain("pairing-token-value", Encoding.UTF8.GetString(onDisk), StringComparison.Ordinal);
        Assert.Single(Directory.GetFiles(_folder));
    }

    [Fact]
    public void ProtectedStore_returns_null_for_a_file_it_cannot_decrypt()
    {
        File.WriteAllBytes(Path.Combine(_folder, "foreign.bin"), [1, 2, 3, 4]);

        Assert.Null(Store().Read("foreign.bin"));
    }

    [Fact]
    public void SettingsStore_creates_settings_once_and_keeps_them()
    {
        var first = new SettingsStore(Store()).Current;
        var reloaded = new SettingsStore(Store()).Current;

        Assert.Equal(first, reloaded);
        Assert.Equal(AppSettings.DefaultPort, first.Port);
    }

    [Fact]
    public void SettingsStore_rotates_only_the_token_and_saves_it()
    {
        var settings = new SettingsStore(Store());
        var before = settings.Current;

        var after = settings.RotateToken();

        Assert.NotEqual(before.Token, after.Token);
        Assert.Equal(before with { Token = after.Token }, after);
        Assert.Equal(after, new SettingsStore(Store()).Current);
    }

    [Fact]
    public void SettingsStore_starts_over_when_the_file_is_unreadable()
    {
        Store().Write("settings.bin", Encoding.UTF8.GetBytes("not json"));

        var settings = new SettingsStore(Store()).Current;

        Assert.False(string.IsNullOrEmpty(settings.Token));
    }

    [Fact]
    public void CertificateStore_reuses_the_saved_certificate_with_its_private_key()
    {
        using var first = CertificateStore.LoadOrCreate(Store());
        using var reloaded = CertificateStore.LoadOrCreate(Store());

        Assert.Equal(first.Thumbprint, reloaded.Thumbprint);
        Assert.True(reloaded.HasPrivateKey);
    }

    [Fact]
    public void PairingService_keeps_the_token_until_revoked()
    {
        var pairing = new PairingService(new SettingsStore(Store()), "fingerprint");
        var shown = pairing.Current();

        Assert.Equal(shown.Token, pairing.Current().Token);

        pairing.Revoke();

        var afterRevoke = pairing.Current();
        Assert.NotEqual(shown.Token, afterRevoke.Token);
        Assert.Equal(shown.DeviceId, afterRevoke.DeviceId);
        Assert.Equal("fingerprint", afterRevoke.Fingerprint);
    }
}
