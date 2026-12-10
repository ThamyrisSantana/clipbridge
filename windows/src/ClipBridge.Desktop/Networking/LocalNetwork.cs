using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace ClipBridge.Desktop.Networking;

internal static class LocalNetwork
{
    /// <summary>
    /// IPv4 addresses of the network adapters that are up and have a gateway, which leaves out
    /// loopback and virtual switches (Hyper-V, WSL, VPN tunnels without a route).
    /// </summary>
    public static IReadOnlyList<string> GetIPv4Addresses() =>
        NetworkInterface.GetAllNetworkInterfaces()
            .Where(adapter => adapter.OperationalStatus == OperationalStatus.Up
                && adapter.NetworkInterfaceType is not (NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel))
            .Select(adapter => adapter.GetIPProperties())
            .Where(properties => properties.GatewayAddresses.Any(gateway => IsIPv4(gateway.Address)))
            .SelectMany(properties => properties.UnicastAddresses)
            .Where(unicast => IsIPv4(unicast.Address))
            .Select(unicast => unicast.Address.ToString())
            .Distinct()
            .ToList();

    private static bool IsIPv4(System.Net.IPAddress address) => address.AddressFamily == AddressFamily.InterNetwork;
}
