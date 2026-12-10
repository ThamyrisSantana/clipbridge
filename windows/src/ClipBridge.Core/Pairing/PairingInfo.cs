using System.Text;

namespace ClipBridge.Core.Pairing;

/// <summary>Everything the phone needs to find and trust this PC; shown as a QR code.</summary>
public sealed record PairingInfo(
    string DeviceId,
    string Name,
    int Port,
    string Fingerprint,
    string Token,
    IReadOnlyList<string> Hosts)
{
    public const int Version = 1;

    public string ToUri()
    {
        var query = new StringBuilder()
            .Append("v=").Append(Version)
            .Append("&id=").Append(Uri.EscapeDataString(DeviceId))
            .Append("&name=").Append(Uri.EscapeDataString(Name))
            .Append("&port=").Append(Port)
            .Append("&fp=").Append(Uri.EscapeDataString(Fingerprint))
            .Append("&token=").Append(Uri.EscapeDataString(Token))
            .Append("&hosts=").Append(Uri.EscapeDataString(string.Join(',', Hosts)));
        return $"clipbridge://pair?{query}";
    }
}
