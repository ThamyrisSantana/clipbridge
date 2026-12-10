using System.ComponentModel;
using System.Runtime.InteropServices;
using ClipBridge.Core.Protocol;

namespace ClipBridge.Desktop.Platform;

/// <summary>
/// Reads and writes the Windows clipboard and reports copies of text and images, through a
/// message-only window registered with AddClipboardFormatListener. Use it on the UI thread.
/// </summary>
internal sealed partial class WindowsClipboard : NativeWindow, IDisposable
{
    private const int WmClipboardUpdate = 0x031D;
    private const nint HwndMessage = -3;

    // Password managers mark secrets with this format to keep them out of clipboard tools.
    private const string ExcludeFromMonitoringFormat = "ExcludeClipboardContentFromMonitorProcessing";

    // Browsers and Office put the original PNG under this name, next to the bitmap.
    private const string PngFormat = "PNG";

    // The exact bytes of an image that came from the phone, so reading it back gives the same fingerprint.
    private const string ImageBytesFormat = "ClipBridge.ImageBytes";

    public WindowsClipboard()
    {
        CreateHandle(new CreateParams { Parent = HwndMessage });
        if (!AddClipboardFormatListener(Handle))
        {
            throw new Win32Exception();
        }
    }

    public event Action<ClipboardContent>? Copied;

    /// <summary>Puts the content on the clipboard, retrying for a moment when another program holds it open.</summary>
    public static void Write(ClipboardContent content)
    {
        switch (content)
        {
            case ClipMessage clip:
                SetDataObject(clip.Text);
                break;
            case ImageMessage image:
                WriteImage(image);
                break;
        }
    }

    public void Dispose()
    {
        RemoveClipboardFormatListener(Handle);
        DestroyHandle();
    }

    protected override void WndProc(ref Message m)
    {
        if (m.Msg == WmClipboardUpdate && TryRead() is { } content)
        {
            Copied?.Invoke(content);
        }

        base.WndProc(ref m);
    }

    private static void SetDataObject(object data) => Clipboard.SetDataObject(data, copy: true, retryTimes: 10, retryDelay: 50);

    private static void WriteImage(ImageMessage image)
    {
        using var stream = new MemoryStream(image.Bytes, writable: false);
        Bitmap bitmap;
        try
        {
            using var decoded = Image.FromStream(stream);
            bitmap = new Bitmap(decoded);
        }
        catch (ArgumentException)
        {
            // Right signature, but not a readable image.
            return;
        }

        using (bitmap)
        {
            var data = new DataObject();
            data.SetImage(bitmap);
            data.SetData(ImageBytesFormat, new MemoryStream(image.Bytes, writable: false));
            if (image.Format == ImageFormat.Png)
            {
                data.SetData(PngFormat, new MemoryStream(image.Bytes, writable: false));
            }

            SetDataObject(data);
        }
    }

    private static ClipboardContent? TryRead()
    {
        try
        {
            if (Clipboard.ContainsData(ExcludeFromMonitoringFormat))
            {
                return null;
            }

            // Text wins: apps such as Excel put a picture of copied text next to it.
            return Clipboard.ContainsText() ? new ClipMessage(Clipboard.GetText())
                : ReadImageBytes() is { } bytes ? new ImageMessage(bytes)
                : null;
        }
        catch (ExternalException)
        {
            // Another program kept the clipboard locked; this copy is skipped.
            return null;
        }
    }

    private static byte[]? ReadImageBytes()
    {
        if ((ReadStream(ImageBytesFormat) ?? ReadStream(PngFormat)) is { } original)
        {
            return original;
        }

        using var image = Clipboard.GetImage();
        if (image is null)
        {
            return null;
        }

        using var png = new MemoryStream();
        image.Save(png, System.Drawing.Imaging.ImageFormat.Png);
        return png.ToArray();
    }

    private static byte[]? ReadStream(string format) =>
        Clipboard.TryGetData<MemoryStream>(format, out var stream) ? stream.ToArray() : null;

    [LibraryImport("user32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool AddClipboardFormatListener(nint hwnd);

    [LibraryImport("user32.dll")]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool RemoveClipboardFormatListener(nint hwnd);
}
