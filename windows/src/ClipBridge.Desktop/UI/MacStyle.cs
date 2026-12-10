using System.Drawing.Drawing2D;

namespace ClipBridge.Desktop.UI;

/// <summary>A macOS-like look: light neutral surfaces, system blue accent, soft rounded shapes.</summary>
internal static class MacStyle
{
    public static readonly Color WindowBackground = Color.FromArgb(0xF5, 0xF5, 0xF7);
    public static readonly Color Surface = Color.White;
    public static readonly Color Text = Color.FromArgb(0x1D, 0x1D, 0x1F);
    public static readonly Color SecondaryText = Color.FromArgb(0x6E, 0x6E, 0x73);
    public static readonly Color Separator = Color.FromArgb(0xE5, 0xE5, 0xEA);
    public static readonly Color Accent = Color.FromArgb(0x00, 0x7A, 0xFF);

    public const int CornerRadius = 12;
    public const int MenuItemRadius = 5;

    // Segoe UI Variable (Windows 11) is the closest system match to the macOS UI font.
    private static readonly string FontFamilyName =
        FontFamily.Families.Any(family => family.Name == "Segoe UI Variable Text") ? "Segoe UI Variable Text" : "Segoe UI";

    public static Font BodyFont() => new(FontFamilyName, 9.75f);

    public static Font TitleFont() => new(FontFamilyName, 15f, FontStyle.Bold);

    public static GraphicsPath RoundedRectangle(RectangleF bounds, float radius)
    {
        var diameter = radius * 2;
        var path = new GraphicsPath();
        path.AddArc(bounds.Left, bounds.Top, diameter, diameter, 180, 90);
        path.AddArc(bounds.Right - diameter, bounds.Top, diameter, diameter, 270, 90);
        path.AddArc(bounds.Right - diameter, bounds.Bottom - diameter, diameter, diameter, 0, 90);
        path.AddArc(bounds.Left, bounds.Bottom - diameter, diameter, diameter, 90, 90);
        path.CloseFigure();
        return path;
    }
}
