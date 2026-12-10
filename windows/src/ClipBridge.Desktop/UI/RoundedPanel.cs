using System.Drawing.Drawing2D;

namespace ClipBridge.Desktop.UI;

/// <summary>A white card with rounded corners and a hairline border.</summary>
internal sealed class RoundedPanel : Panel
{
    public RoundedPanel()
    {
        SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.UserPaint, true);
        BackColor = MacStyle.Surface;
    }

    protected override void OnPaintBackground(PaintEventArgs e)
    {
        // Outside the rounded shape the parent's color shows through.
        using (var parentBrush = new SolidBrush(Parent?.BackColor ?? MacStyle.WindowBackground))
        {
            e.Graphics.FillRectangle(parentBrush, ClientRectangle);
        }

        e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
        using var shape = MacStyle.RoundedRectangle(new RectangleF(0, 0, Width - 1, Height - 1), MacStyle.CornerRadius);
        using var fill = new SolidBrush(BackColor);
        using var border = new Pen(MacStyle.Separator);
        e.Graphics.FillPath(fill, shape);
        e.Graphics.DrawPath(border, shape);
    }
}
