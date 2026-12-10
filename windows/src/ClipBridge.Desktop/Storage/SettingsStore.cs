using System.Text.Json;
using System.Text.Json.Serialization;
using ClipBridge.Core.Security;

namespace ClipBridge.Desktop.Storage;

internal sealed record AppSettings(string DeviceId, int Port, string Token)
{
    public const int DefaultPort = 47820;

    public static AppSettings CreateNew() => new(Secrets.NewDeviceId(), DefaultPort, Secrets.NewToken());
}

/// <summary>Loads the settings once and saves every change. <see cref="Current"/> may be read from any thread.</summary>
internal sealed class SettingsStore
{
    private const string FileName = "settings.bin";

    private readonly ProtectedStore _store;
    private volatile AppSettings _current;

    public SettingsStore(ProtectedStore store)
    {
        _store = store;
        _current = Load() ?? Save(AppSettings.CreateNew());
    }

    public AppSettings Current => _current;

    /// <summary>Issues a new pairing token; the previously paired phone can no longer connect.</summary>
    public AppSettings RotateToken() => _current = Save(_current with { Token = Secrets.NewToken() });

    private AppSettings? Load()
    {
        var bytes = _store.Read(FileName);
        try
        {
            return bytes is null ? null : JsonSerializer.Deserialize(bytes, SettingsJsonContext.Default.AppSettings);
        }
        catch (JsonException)
        {
            return null;
        }
    }

    private AppSettings Save(AppSettings settings)
    {
        _store.Write(FileName, JsonSerializer.SerializeToUtf8Bytes(settings, SettingsJsonContext.Default.AppSettings));
        return settings;
    }
}

[JsonSerializable(typeof(AppSettings))]
internal sealed partial class SettingsJsonContext : JsonSerializerContext;
