using ClipBridge.Core.Security;
using ClipBridge.Desktop.Networking;
using ClipBridge.Desktop.Storage;
using ClipBridge.Desktop.UI;

namespace ClipBridge.Desktop;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        using var singleInstance = new Mutex(initiallyOwned: true, @"Local\ClipBridge", out var isFirstInstance);
        if (!isFirstInstance)
        {
            return;
        }

        ApplicationConfiguration.Initialize();

        var store = ProtectedStore.ForCurrentUser();
        var settings = new SettingsStore(store);
        using var certificate = CertificateStore.LoadOrCreate(store);
        var fingerprint = Secrets.Fingerprint(certificate);
        var port = settings.Current.Port;

        SyncServer server;
        try
        {
            server = SyncServer.StartAsync(port, certificate, () => settings.Current.Token).GetAwaiter().GetResult();
        }
        catch (IOException)
        {
            MessageBox.Show(UiText.PortInUse(port), UiText.AppName, MessageBoxButtons.OK, MessageBoxIcon.Error);
            return;
        }

        using (MdnsAdvertiser.TryStart(settings.Current.DeviceId, port))
        using (var tray = new TrayAppContext(server, new PairingService(settings, fingerprint)))
        {
            Application.Run(tray);
        }

        server.DisposeAsync().AsTask().GetAwaiter().GetResult();
    }
}
