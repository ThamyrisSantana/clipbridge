using ClipBridge.Desktop.Platform;
using QRCoder;

namespace ClipBridge.Desktop.UI;

/// <summary>Shows the pairing QR code on a card, in the macOS-like style of <see cref="MacStyle"/>.</summary>
internal sealed class PairingForm : Form
{
    private const int PixelsPerModule = 6;
    // Four modules of white around the code: the quiet zone scanners expect.
    private const int CardPadding = 4 * PixelsPerModule;

    private readonly Image _qrCode;

    public PairingForm(string pairingUri, string pcName)
    {
        _qrCode = RenderQrCode(pairingUri);
        var contentWidth = _qrCode.Width + (2 * CardPadding);

        Text = UiText.PairingTitle;
        Font = MacStyle.BodyFont();
        ForeColor = MacStyle.Text;
        BackColor = MacStyle.WindowBackground;
        FormBorderStyle = FormBorderStyle.FixedDialog;
        MaximizeBox = false;
        MinimizeBox = false;
        ShowIcon = false;
        StartPosition = FormStartPosition.CenterScreen;
        AutoSize = true;
        AutoSizeMode = AutoSizeMode.GrowAndShrink;

        var card = new RoundedPanel { Size = new Size(contentWidth, contentWidth), Padding = new Padding(CardPadding) };
        card.Controls.Add(new PictureBox { Image = _qrCode, SizeMode = PictureBoxSizeMode.AutoSize, Location = new Point(CardPadding, CardPadding) });

        var layout = new FlowLayoutPanel
        {
            FlowDirection = FlowDirection.TopDown,
            AutoSize = true,
            WrapContents = false,
            Padding = new Padding(28, 20, 28, 28),
        };
        layout.Controls.Add(new Label
        {
            Text = UiText.PairingTitle,
            Font = MacStyle.TitleFont(),
            AutoSize = true,
            Margin = new Padding(0, 0, 0, 6),
        });
        layout.Controls.Add(new Label
        {
            Text = UiText.PairingHint(pcName),
            ForeColor = MacStyle.SecondaryText,
            AutoSize = true,
            MaximumSize = new Size(contentWidth, 0),
            Margin = new Padding(0, 0, 0, 18),
        });
        layout.Controls.Add(card);
        Controls.Add(layout);
    }

    protected override void OnHandleCreated(EventArgs e)
    {
        base.OnHandleCreated(e);
        WindowCorners.Round(Handle);
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            _qrCode.Dispose();
        }

        base.Dispose(disposing);
    }

    private static Bitmap RenderQrCode(string text)
    {
        using var data = QRCodeGenerator.GenerateQrCode(text, QRCodeGenerator.ECCLevel.M);
        // No quiet zone of its own: the card's padding is the margin around the code.
        using var png = new MemoryStream(new PngByteQRCode(data).GetGraphic(PixelsPerModule, drawQuietZones: false));
        using var decoded = Image.FromStream(png);
        return new Bitmap(decoded);
    }
}
