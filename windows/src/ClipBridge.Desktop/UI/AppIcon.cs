namespace ClipBridge.Desktop.UI;

internal static class AppIcon
{
    private const string ResourceName = "ClipBridge.ico";

    public static Icon Load(Size size)
    {
        using var stream = typeof(AppIcon).Assembly.GetManifestResourceStream(ResourceName)
            ?? throw new InvalidOperationException($"Missing embedded resource {ResourceName}.");
        return new Icon(stream, size);
    }
}
