using ClipBridge.Core.Pairing;

namespace ClipBridge.Core.Tests;

public class PairingInfoTests
{
    [Fact]
    public void ToUri_escapes_values_and_joins_hosts()
    {
        var info = new PairingInfo("ab12", "PC da Sala", 47820, "f-p_", "t+k/", ["192.168.0.10", "10.0.0.2"]);

        Assert.Equal(
            "clipbridge://pair?v=1&id=ab12&name=PC%20da%20Sala&port=47820&fp=f-p_&token=t%2Bk%2F&hosts=192.168.0.10%2C10.0.0.2",
            info.ToUri());
    }
}
