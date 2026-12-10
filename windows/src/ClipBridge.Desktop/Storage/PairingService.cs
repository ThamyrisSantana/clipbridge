using ClipBridge.Core.Pairing;
using ClipBridge.Desktop.Networking;

namespace ClipBridge.Desktop.Storage;

/// <summary>
/// What the pairing QR code shows, and revoking it. Showing the code never changes the token, so
/// opening the pairing window keeps an already paired phone connected.
/// </summary>
internal sealed class PairingService(SettingsStore settings, string certificateFingerprint)
{
    public PairingInfo Current()
    {
        var current = settings.Current;
        return new PairingInfo(current.DeviceId, Environment.MachineName, current.Port, certificateFingerprint,
            current.Token, LocalNetwork.GetIPv4Addresses());
    }

    /// <summary>Issues a new token: the paired phone can no longer connect until it scans the new code.</summary>
    public void Revoke() => settings.RotateToken();
}
