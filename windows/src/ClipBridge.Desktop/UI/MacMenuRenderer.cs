using System.Drawing.Drawing2D;
using ClipBridge.Desktop.Platform;

namespace ClipBridge.Desktop.UI;

/// <summary>Draws a context menu like a macOS menu: white, rounded, blue highlight with white text.</summary>
internal sealed class MacMenuRenderer : ToolStripProfessionalRenderer
{
    private const int HighlightInset = 5;

    /// <summary>Styles a menu and its items; call before items are shown.</summary>
    public static void Apply(ContextMenuStrip menu)
    {
        menu.Renderer = new MacMenuRenderer();
        menu.Font = MacStyle.BodyFont();
        // A check column (for "Start with Windows") but no icon column, as in macOS menus.
        menu.ShowImageMargin = false;
        menu.ShowCheckMargin = true;
        menu.Padding = new Padding(0, 5, 0, 5);
        menu.HandleCreated += (_, _) => WindowCorners.Round(menu.Handle);
        foreach (ToolStripItem item in menu.Items)
        {
            item.Padding = new Padding(8, 3, 16, 3);
            item.ForeColor = MacStyle.Text;
        }
    }

    protected override void OnRenderToolStripBackground(ToolStripRenderEventArgs e)
    {
        using var brush = new SolidBrush(MacStyle.Surface);
        e.Graphics.FillRectangle(brush, e.AffectedBounds);
    }

    // The rounded window frame from DWM is the border.
    protected override void OnRenderToolStripBorder(ToolStripRenderEventArgs e)
    {
    }

    protected override void OnRenderMenuItemBackground(ToolStripItemRenderEventArgs e)
    {
        if (!e.Item.Selected || !e.Item.Enabled)
        {
            return;
        }

        var bounds = new RectangleF(HighlightInset, 0, e.Item.Width - (2 * HighlightInset) - 1, e.Item.Height - 1);
        e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
        using var path = MacStyle.RoundedRectangle(bounds, MacStyle.MenuItemRadius);
        using var brush = new SolidBrush(MacStyle.Accent);
        e.Graphics.FillPath(brush, path);
    }

    protected override void OnRenderItemText(ToolStripItemTextRenderEventArgs e)
    {
        e.TextColor = !e.Item.Enabled ? MacStyle.SecondaryText
            : e.Item.Selected ? Color.White
            : MacStyle.Text;
        base.OnRenderItemText(e);
    }

    protected override void OnRenderSeparator(ToolStripSeparatorRenderEventArgs e)
    {
        var y = e.Item.Height / 2;
        using var pen = new Pen(MacStyle.Separator);
        e.Graphics.DrawLine(pen, 2 * HighlightInset, y, e.Item.Width - (2 * HighlightInset), y);
    }

    protected override void OnRenderItemCheck(ToolStripItemImageRenderEventArgs e)
    {
        var color = e.Item.Selected ? Color.White : MacStyle.Text;
        TextRenderer.DrawText(e.Graphics, "✓", e.Item.Font, e.ImageRectangle, color,
            TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter);
    }
}
