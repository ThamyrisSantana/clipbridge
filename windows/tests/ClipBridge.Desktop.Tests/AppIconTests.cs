using ClipBridge.Desktop.UI;

namespace ClipBridge.Desktop.Tests;

public class AppIconTests
{
    [Theory]
    [InlineData(16)]
    [InlineData(20)]
    [InlineData(32)]
    public void Loads_the_embedded_icon_at_tray_sizes(int size)
    {
        using var icon = AppIcon.Load(new Size(size, size));

        Assert.Equal(new Size(size, size), icon.Size);
    }
}
