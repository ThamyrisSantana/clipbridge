using System.Net;
using System.Net.Sockets;
using System.Net.WebSockets;
using System.Security.Cryptography.X509Certificates;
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
    public async Task Delivers_images_larger_than_one_receive_chunk()
    {
        var received = new TaskCompletionSource<ProtocolMessage>();
        _server.MessageReceived += message => received.TrySetResult(message);
        using var phone = await ConnectAsync(Token);
        var bytes = new byte[300 * 1024];
        Random.Shared.NextBytes(bytes);
        new byte[] { 0xFF, 0xD8, 0xFF }.CopyTo(bytes, 0);

        await SendAsync(phone, new ImageMessage(bytes));
        var fromPhone = Assert.IsType<ImageMessage>(await received.Task.WaitAsync(Timeout));
        Assert.True(bytes.SequenceEqual(fromPhone.Bytes));

        // Read while the server sends: a frame this large does not fit in the socket buffers.
        var receiving = ReceiveAsync(phone);
        await _server.SendAsync(new ImageMessage(bytes));
        var fromPc = Assert.IsType<ImageMessage>(await receiving);
        Assert.True(bytes.SequenceEqual(fromPc.Bytes));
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

    private static async Task SendAsync(WebSocket socket, ProtocolMessage message)
    {
        var frame = MessageCodec.Encode(message);
        var type = frame.IsBinary ? WebSocketMessageType.Binary : WebSocketMessageType.Text;
        using var timeout = new CancellationTokenSource(Timeout);
        await socket.SendAsync(frame.Payload, type, endOfMessage: true, timeout.Token);
    }

    private static async Task<ProtocolMessage?> ReceiveAsync(WebSocket socket)
    {
        using var timeout = new CancellationTokenSource(Timeout);
        using var payload = new MemoryStream();
        var buffer = new byte[16 * 1024];
        ValueWebSocketReceiveResult result;
        do
        {
            result = await socket.ReceiveAsync(buffer.AsMemory(), timeout.Token);
            payload.Write(buffer, 0, result.Count);
        }
        while (!result.EndOfMessage);

        return MessageCodec.TryDecode(new Frame(result.MessageType == WebSocketMessageType.Binary, payload.ToArray()));
    }

    private static int FreePort()
    {
        using var listener = new TcpListener(IPAddress.Loopback, 0);
        listener.Start();
        return ((IPEndPoint)listener.LocalEndpoint).Port;
    }
}
