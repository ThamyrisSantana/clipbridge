using ClipBridge.Core.Pairing;
using ClipBridge.Core.Protocol;
using ClipBridge.Core.Sync;
using ClipBridge.Desktop.Networking;
using ClipBridge.Desktop.Platform;

namespace ClipBridge.Desktop.UI;

/// <summary>The tray icon and its menu; wires the clipboard to the server. Lives on the UI thread.</summary>
internal sealed class TrayAppContext : ApplicationContext
{
    private readonly SyncServer _server;
    private readonly Func<PairingInfo> _newPairing;
    private readonly SynchronizationContext _ui = new WindowsFormsSynchronizationContext();
    private readonly WindowsClipboard _clipboard = new();
    private readonly ClipboardEchoGuard _echoGuard = new();
    private readonly NotifyIcon _tray;
    private readonly ToolStripMenuItem _status = new(UiText.StatusWaiting) { Enabled = false };
    private PairingForm? _pairingForm;

    /// <param name="newPairing">Issues a new token and returns what the QR code must carry.</param>
    public TrayAppContext(SyncServer server, Func<PairingInfo> newPairing)
    {
        _server = server;
        _newPairing = newPairing;

        var startWithWindows = new ToolStripMenuItem(UiText.StartWithWindows) { Checked = StartupRegistration.IsEnabled, CheckOnClick = true };
        startWithWindows.CheckedChanged += (_, _) => StartupRegistration.SetEnabled(startWithWindows.Checked);

        var menu = new ContextMenuStrip();
        menu.Items.AddRange([
            _status,
            new ToolStripSeparator(),
            new ToolStripMenuItem(UiText.PairPhone, null, (_, _) => ShowPairing()),
            startWithWindows,
            new ToolStripSeparator(),
            new ToolStripMenuItem(UiText.Exit, null, (_, _) => ExitThread()),
        ]);
        MacMenuRenderer.Apply(menu);

        _tray = new NotifyIcon { Icon = AppIcon.Create(), Text = UiText.AppName, ContextMenuStrip = menu, Visible = true };
        _tray.DoubleClick += (_, _) => ShowPairing();

        _clipboard.TextCopied += OnLocalTextCopied;
        _server.MessageReceived += message => _ui.Post(_ => OnMessage(message), null);
        _server.PeerDisconnected += () => _ui.Post(_ => SetStatus(UiText.StatusWaiting), null);
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            _tray.Visible = false;
            _tray.Icon?.Dispose();
            _tray.ContextMenuStrip?.Dispose();
            _tray.Dispose();
            _clipboard.Dispose();
            _pairingForm?.Dispose();
        }

        base.Dispose(disposing);
    }

    private void OnLocalTextCopied(string text)
    {
        // Only counted as synced when a phone is there to receive it.
        if (_server.IsConnected && _echoGuard.ShouldSend(text))
        {
            _ = _server.SendAsync(new ClipMessage(text));
        }
    }

    private void OnMessage(ProtocolMessage message)
    {
        switch (message)
        {
            case HelloMessage hello:
                SetStatus(UiText.StatusConnected(hello.Name));
                _pairingForm?.Close();
                break;
            case ClipMessage clip:
                _echoGuard.MarkReceived(clip.Text);
                WindowsClipboard.SetText(clip.Text);
                break;
        }
    }

    private void ShowPairing()
    {
        if (_pairingForm is { IsDisposed: false })
        {
            _pairingForm.Activate();
            return;
        }

        var pairing = _newPairing();
        _server.DisconnectPeer();
        _pairingForm = new PairingForm(pairing.ToUri(), pairing.Name);
        _pairingForm.FormClosed += (_, _) => _pairingForm = null;
        _pairingForm.Show();
    }

    private void SetStatus(string status)
    {
        // NotifyIcon tooltips are limited to 127 characters.
        const int maxTooltipLength = 127;
        var tooltip = $"{UiText.AppName} — {status}";
        _status.Text = status;
        _tray.Text = tooltip.Length <= maxTooltipLength ? tooltip : tooltip[..maxTooltipLength];
    }
}
