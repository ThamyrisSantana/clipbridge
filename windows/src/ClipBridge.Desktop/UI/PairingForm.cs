using QRCoder;

namespace ClipBridge.Desktop.UI;

/// <summary>Shows the pairing QR code.</summary>
internal sealed class PairingForm : Form
{
    private const int PixelsPerModule = 6;

    private readonly Image _qrCode;

    public PairingForm(string pairingUri, string pcName)
    {
        _qrCode = RenderQrCode(pairingUri);

        Text = UiText.PairingTitle;
        FormBorderStyle = FormBorderStyle.FixedDialog;
        MaximizeBox = false;
        MinimizeBox = false;
        StartPosition = FormStartPosition.CenterScreen;
        AutoSize = true;
        AutoSizeMode = AutoSizeMode.GrowAndShrink;
        Padding = new Padding(16);
        BackColor = Color.White;

        var layout = new FlowLayoutPanel { FlowDirection = FlowDirection.TopDown, AutoSize = true, WrapContents = false };
        layout.Controls.Add(new Label
        {
            Text = UiText.PairingHint(pcName),
            AutoSize = true,
            MaximumSize = new Size(_qrCode.Width, 0),
            Margin = new Padding(0, 0, 0, 12),
        });
        layout.Controls.Add(new PictureBox { Image = _qrCode, SizeMode = PictureBoxSizeMode.AutoSize });
        Controls.Add(layout);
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
        using var png = new MemoryStream(new PngByteQRCode(data).GetGraphic(PixelsPerModule));
        using var decoded = Image.FromStream(png);
        return new Bitmap(decoded);
    }
}
