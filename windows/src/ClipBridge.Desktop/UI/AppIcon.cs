namespace ClipBridge.Desktop.UI;

/// <summary>Assets/ClipBridge.ico, which is also the icon of the exe and of the installer.</summary>
internal static class AppIcon
{
    private const string ResourceName = "ClipBridge.ico";

    /// <summary>Loads the frame that best fits <paramref name="size"/>.</summary>
    public static Icon Load(Size size)
    {
        using var stream = typeof(AppIcon).Assembly.GetManifestResourceStream(ResourceName)
            ?? throw new InvalidOperationException($"Missing embedded resource {ResourceName}.");
        return new Icon(stream, size);
    }
}
