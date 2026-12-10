using System.Runtime.InteropServices;

namespace ClipBridge.Desktop.Platform;

internal static partial class WindowCorners
{
    private const int DwmwaWindowCornerPreference = 33;
    private const int DwmwcpRound = 2;

    public static void Round(nint windowHandle)
    {
        var preference = DwmwcpRound;
        _ = DwmSetWindowAttribute(windowHandle, DwmwaWindowCornerPreference, ref preference, sizeof(int));
    }

    [LibraryImport("dwmapi.dll")]
    private static partial int DwmSetWindowAttribute(nint hwnd, int attribute, ref int value, int size);
}
