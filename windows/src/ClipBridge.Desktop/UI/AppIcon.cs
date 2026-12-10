using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Runtime.InteropServices;

namespace ClipBridge.Desktop.UI;

/// <summary>Draws the tray icon: the system "paste" glyph on a blue disc, so no image file is needed.</summary>
internal static partial class AppIcon
{
    private const int Size = 32;
    private const string PasteGlyph = "";
    private static readonly Color Accent = Color.FromArgb(0x25, 0x63, 0xEB);

    public static Icon Create()
    {
        using var bitmap = new Bitmap(Size, Size);
        using (var graphics = Graphics.FromImage(bitmap))
        {
            graphics.SmoothingMode = SmoothingMode.AntiAlias;
            graphics.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
            using var background = new SolidBrush(Accent);
            graphics.FillEllipse(background, 0, 0, Size - 1, Size - 1);

            using var font = new Font("Segoe MDL2 Assets", 16, GraphicsUnit.Pixel);
            using var centered = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center };
            graphics.DrawString(PasteGlyph, font, Brushes.White, new RectangleF(0, 0, Size, Size), centered);
        }

        var handle = bitmap.GetHicon();
        try
        {
            using var borrowed = Icon.FromHandle(handle);
            return (Icon)borrowed.Clone();
        }
        finally
        {
            DestroyIcon(handle);
        }
    }

    [LibraryImport("user32.dll")]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool DestroyIcon(nint handle);
}
