using System.Net;
using System.Net.Sockets;
using System.Net.WebSockets;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using ClipBridge.Core.Protocol;
using ClipBridge.Core.Security;
using ClipBridge.Desktop.Networking;
using ClipBridge.Desktop.Storage;

namespace ClipBridge.Desktop.Tests;

/// <summary>Runs the real server on a free port and talks to it as the phone does: pinned TLS plus bearer token.</summary>
public sealed class SyncServerTests : IAsyncLifetime
{
    private const string Token = "test-token";
    private static readonly TimeSpan Timeout = TimeSpan.FromSeconds(5);

    private readonly string _folder = Directory.CreateTempSubdirectory("clipbridge-tests-").FullName;
    private readonly int _port = FreePort();
    private X509Certificate2 _certificate = null!;
    private SyncServer _server = null!;

    public async Task InitializeAsync()
    {
        _certificate = CertificateStore.LoadOrCreate(new ProtectedStore(_folder));
        _server = await SyncServer.StartAsync(_port, _certificate, () => Token);
    }

    public async Task DisposeAsync()
    {
        await _server.DisposeAsync();
        _certificate.Dispose();
        Directory.Delete(_folder, recursive: true);
    }

    [Fact]
    public async Task Rejects_a_wrong_token()
    {
        await Assert.ThrowsAsync<WebSocketException>(() => ConnectAsync("wrong-token"));
        Assert.False(_server.IsConnected);
    }

    [Fact]
    public async Task Delivers_messages_in_both_directions()
    {
        var received = new TaskCompletionSource<ProtocolMessage>();
        _server.MessageReceived += message => received.TrySetResult(message);
        using var phone = await ConnectAsync(Token);

        await SendAsync(phone, new ClipMessage("do celular"));
        Assert.Equal(new ClipMessage("do celular"), await received.Task.WaitAsync(Timeout));

        await _server.SendAsync(new ClipMessage("do PC"));
        Assert.Equal(new ClipMessage("do PC"), await ReceiveAsync(phone));
    }

    [Fact]
    public async Task Reports_the_disconnect_of_the_current_phone_only()
    {
        var disconnects = 0;
        var disconnected = new TaskCompletionSource();
        _server.PeerDisconnected += () =>
        {
            Interlocked.Increment(ref disconnects);
            disconnected.TrySetResult();
        };

        using var first = await ConnectAsync(Token);
        using var second = await ConnectAsync(Token);
        await second.CloseAsync(WebSocketCloseStatus.NormalClosure, null, CancellationToken.None);

        await disconnected.Task.WaitAsync(Timeout);
        Assert.Equal(1, disconnects);
    }

    private async Task<ClientWebSocket> ConnectAsync(string token)
    {
        var fingerprint = Secrets.Fingerprint(_certificate);
        var socket = new ClientWebSocket();
        socket.Options.SetRequestHeader("Authorization", $"Bearer {token}");
        socket.Options.RemoteCertificateValidationCallback = (_, certificate, _, _) =>
            certificate is not null && Secrets.Fingerprint(new X509Certificate2(certificate)) == fingerprint;
        try
        {
            await socket.ConnectAsync(new Uri($"wss://127.0.0.1:{_port}{SyncServer.Path}"), CancellationToken.None);
            return socket;
        }
        catch
        {
            socket.Dispose();
            throw;
        }
    }

    private static Task SendAsync(WebSocket socket, ProtocolMessage message) =>
        socket.SendAsync(Encoding.UTF8.GetBytes(MessageCodec.Encode(message)), WebSocketMessageType.Text, true, CancellationToken.None);

    private static async Task<ProtocolMessage?> ReceiveAsync(WebSocket socket)
    {
        var buffer = new byte[4096];
        using var timeout = new CancellationTokenSource(Timeout);
        var result = await socket.ReceiveAsync(buffer, timeout.Token);
        return MessageCodec.TryDecode(Encoding.UTF8.GetString(buffer, 0, result.Count));
    }

    private static int FreePort()
    {
        using var listener = new TcpListener(IPAddress.Loopback, 0);
        listener.Start();
        return ((IPEndPoint)listener.LocalEndpoint).Port;
    }
}
