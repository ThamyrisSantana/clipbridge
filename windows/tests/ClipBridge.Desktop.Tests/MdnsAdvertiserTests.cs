using ClipBridge.Desktop.Networking;

namespace ClipBridge.Desktop.Tests;

public class MdnsAdvertiserTests
{
    [Fact]
    public void Registers_with_the_windows_mdns_responder()
    {
        using var advertiser = MdnsAdvertiser.TryStart("0123456789abcdef", 47899);

        Assert.NotNull(advertiser);
    }
}
