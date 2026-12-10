using System.ComponentModel;
using System.Runtime.InteropServices;

namespace ClipBridge.Desktop.Platform;

/// <summary>
/// Reads and writes the Windows clipboard and reports text copies, through a message-only window
/// registered with AddClipboardFormatListener. Use it on the UI thread.
/// </summary>
internal sealed partial class WindowsClipboard : NativeWindow, IDisposable
{
    private const int WmClipboardUpdate = 0x031D;
    private const nint HwndMessage = -3;

    // Password managers mark secrets with this format to keep them out of clipboard tools.
    private const string ExcludeFromMonitoringFormat = "ExcludeClipboardContentFromMonitorProcessing";

    public WindowsClipboard()
    {
        CreateHandle(new CreateParams { Parent = HwndMessage });
        if (!AddClipboardFormatListener(Handle))
        {
            throw new Win32Exception();
        }
    }

    public event Action<string>? TextCopied;

    /// <summary>Retries for a moment when another program holds the clipboard open.</summary>
    public static void SetText(string text) => Clipboard.SetDataObject(text, copy: true, retryTimes: 10, retryDelay: 50);

    public void Dispose()
    {
        RemoveClipboardFormatListener(Handle);
        DestroyHandle();
    }

    protected override void WndProc(ref Message m)
    {
        if (m.Msg == WmClipboardUpdate && TryGetText() is { } text)
        {
            TextCopied?.Invoke(text);
        }

        base.WndProc(ref m);
    }

    private static string? TryGetText()
    {
        try
        {
            return Clipboard.ContainsText() && !Clipboard.ContainsData(ExcludeFromMonitoringFormat)
                ? Clipboard.GetText()
                : null;
        }
        catch (ExternalException)
        {
            // Another program kept the clipboard locked; this copy is skipped.
            return null;
        }
    }

    [LibraryImport("user32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool AddClipboardFormatListener(nint hwnd);

    [LibraryImport("user32.dll")]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static partial bool RemoveClipboardFormatListener(nint hwnd);
}
