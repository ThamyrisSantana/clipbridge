using ClipBridge.Core.Protocol;
using ClipBridge.Core.Sync;
using ClipBridge.Desktop.Networking;
using ClipBridge.Desktop.Platform;
using ClipBridge.Desktop.Storage;

namespace ClipBridge.Desktop.UI;

/// <summary>The tray icon and its menu; wires the clipboard to the server. Lives on the UI thread.</summary>
internal sealed class TrayAppContext : ApplicationContext
{
    private readonly SyncServer _server;
    private readonly PairingService _pairing;
    private readonly SynchronizationContext _ui = new WindowsFormsSynchronizationContext();
    private readonly WindowsClipboard _clipboard = new();
    private readonly ClipboardEchoGuard _echoGuard = new();
    private readonly NotifyIcon _tray;
    private readonly ToolStripMenuItem _status = new(UiText.StatusWaiting) { Enabled = false };
    private PairingForm? _pairingForm;

    public TrayAppContext(SyncServer server, PairingService pairing)
    {
        _server = server;
        _pairing = pairing;

        var startWithWindows = new ToolStripMenuItem(UiText.StartWithWindows) { Checked = StartupRegistration.IsEnabled, CheckOnClick = true };
        startWithWindows.CheckedChanged += (_, _) => StartupRegistration.SetEnabled(startWithWindows.Checked);

        var menu = new ContextMenuStrip();
        menu.Items.AddRange([
            _status,
            new ToolStripSeparator(),
            new ToolStripMenuItem(UiText.PairPhone, null, (_, _) => ShowPairing()),
            new ToolStripMenuItem(UiText.UnpairPhone, null, (_, _) => ConfirmUnpair()),
            new ToolStripSeparator(),
            startWithWindows,
            new ToolStripSeparator(),
            new ToolStripMenuItem(UiText.Exit, null, (_, _) => ExitThread()),
        ]);
        MacMenuRenderer.Apply(menu);

        _tray = new NotifyIcon { Icon = AppIcon.Load(SystemInformation.SmallIconSize), Text = UiText.AppName, ContextMenuStrip = menu, Visible = true };
        // Left click opens the same menu as right click, like a macOS menu bar item.
        _tray.MouseUp += (_, e) =>
        {
            if (e.Button == MouseButtons.Left)
            {
                ShowTrayMenu();
            }
        };

        _clipboard.Copied += OnLocalCopied;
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

    private void OnLocalCopied(ClipboardContent content)
    {
        // Only counted as synced when a phone is there to receive it.
        if (_server.IsConnected && _echoGuard.ShouldSend(content))
        {
            _ = _server.SendAsync(content);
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
            case ClipboardContent content:
                _echoGuard.MarkReceived(content);
                WindowsClipboard.Write(content);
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

        var pairing = _pairing.Current();
        _pairingForm = new PairingForm(pairing.ToUri(), pairing.Name);
        _pairingForm.FormClosed += (_, _) => _pairingForm = null;
        _pairingForm.Show();
    }

    private void ConfirmUnpair()
    {
        var answer = MessageBox.Show(UiText.UnpairConfirmation, UiText.UnpairPhone, MessageBoxButtons.OKCancel,
            MessageBoxIcon.Warning, MessageBoxDefaultButton.Button2);
        if (answer != DialogResult.OK)
        {
            return;
        }

        _pairingForm?.Close();
        _pairing.Revoke();
        _server.DisconnectPeer();
    }

    private void ShowTrayMenu()
    {
        // NotifyIcon only exposes this privately; it is what right click calls, and it makes the
        // menu close when the user clicks elsewhere (ContextMenuStrip.Show alone does not).
        typeof(NotifyIcon)
            .GetMethod("ShowContextMenu", System.Reflection.BindingFlags.Instance | System.Reflection.BindingFlags.NonPublic)?
            .Invoke(_tray, null);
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
