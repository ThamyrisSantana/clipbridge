using System.Text;

namespace ClipBridge.Core.Pairing;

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
