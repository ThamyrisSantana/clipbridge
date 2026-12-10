using System.Buffers;
using System.Net.WebSockets;
using System.Security.Cryptography.X509Certificates;
using ClipBridge.Core.Protocol;
using ClipBridge.Core.Security;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;

namespace ClipBridge.Desktop.Networking;

/// <summary>
/// The TLS WebSocket endpoint the phone connects to (docs/protocol.md). One phone at a time: a new
/// connection replaces the previous one. Events are raised on thread-pool threads.
/// </summary>
internal sealed class SyncServer : IAsyncDisposable
{
    public const string Path = "/v1/ws";

    private const int ReceiveChunkBytes = 16 * 1024;
    private static readonly TimeSpan KeepAliveInterval = TimeSpan.FromSeconds(15);

    private readonly WebApplication _app;
    private readonly Func<string> _currentToken;
    private readonly SemaphoreSlim _sendLock = new(1, 1);
    private WebSocket? _peer;

    private SyncServer(WebApplication app, Func<string> currentToken)
    {
        _app = app;
        _currentToken = currentToken;
    }

    public event Action<ProtocolMessage>? MessageReceived;

    public event Action? PeerDisconnected;

    public bool IsConnected => Volatile.Read(ref _peer)?.State == WebSocketState.Open;

    /// <param name="currentToken">Read on every connection attempt, so a rotated token applies at once.</param>
    public static async Task<SyncServer> StartAsync(int port, X509Certificate2 certificate, Func<string> currentToken)
    {
        var builder = WebApplication.CreateSlimBuilder(new WebApplicationOptions { ContentRootPath = AppContext.BaseDirectory });
        builder.Logging.ClearProviders();
        builder.WebHost.UseKestrelHttpsConfiguration();
        builder.WebHost.ConfigureKestrel(kestrel => kestrel.ListenAnyIP(port, listen => listen.UseHttps(certificate)));

        var app = builder.Build();
        var server = new SyncServer(app, currentToken);
        app.UseWebSockets(new WebSocketOptions { KeepAliveInterval = KeepAliveInterval });
        app.Map(Path, server.HandleAsync);
        await app.StartAsync().ConfigureAwait(false);
        return server;
    }

    /// <summary>Sends to the connected phone; does nothing when none is connected.</summary>
    public async Task SendAsync(ProtocolMessage message)
    {
        if (Volatile.Read(ref _peer) is not { State: WebSocketState.Open } socket)
        {
            return;
        }

        var frame = MessageCodec.Encode(message);
        var type = frame.IsBinary ? WebSocketMessageType.Binary : WebSocketMessageType.Text;
        await _sendLock.WaitAsync().ConfigureAwait(false);
        try
        {
            await socket.SendAsync(frame.Payload, type, endOfMessage: true, CancellationToken.None).ConfigureAwait(false);
        }
        catch (WebSocketException)
        {
            // The connection broke; the receive loop notices it and reports the disconnect.
        }
        finally
        {
            _sendLock.Release();
        }
    }

    /// <summary>Drops the current phone, for example after a new pairing token was issued.</summary>
    public void DisconnectPeer() => Volatile.Read(ref _peer)?.Abort();

    public async ValueTask DisposeAsync()
    {
        DisconnectPeer();
        await _app.StopAsync().ConfigureAwait(false);
        await _app.DisposeAsync().ConfigureAwait(false);
        _sendLock.Dispose();
    }

    private async Task HandleAsync(HttpContext context)
    {
        if (!context.WebSockets.IsWebSocketRequest)
        {
            context.Response.StatusCode = StatusCodes.Status400BadRequest;
            return;
        }

        if (!Secrets.TokenMatches(_currentToken(), BearerToken(context.Request)))
        {
            context.Response.StatusCode = StatusCodes.Status401Unauthorized;
            return;
        }

        using var socket = await context.WebSockets.AcceptWebSocketAsync().ConfigureAwait(false);
        Interlocked.Exchange(ref _peer, socket)?.Abort();
        try
        {
            await ReceiveLoopAsync(socket, context.RequestAborted).ConfigureAwait(false);
        }
        catch (Exception e) when (e is WebSocketException or InvalidDataException or OperationCanceledException)
        {
            // A dropped or misbehaving connection ends like a normal close.
        }
        finally
        {
            // Only the current peer reports a disconnect; a replaced one is already superseded.
            if (Interlocked.CompareExchange(ref _peer, null, socket) == socket)
            {
                PeerDisconnected?.Invoke();
            }
        }
    }

    private async Task ReceiveLoopAsync(WebSocket socket, CancellationToken cancellationToken)
    {
        var frame = new ArrayBufferWriter<byte>(ReceiveChunkBytes);
        while (true)
        {
            var result = await socket.ReceiveAsync(frame.GetMemory(ReceiveChunkBytes), cancellationToken).ConfigureAwait(false);
            if (result.MessageType == WebSocketMessageType.Close)
            {
                await socket.CloseOutputAsync(WebSocketCloseStatus.NormalClosure, null, cancellationToken).ConfigureAwait(false);
                return;
            }

            frame.Advance(result.Count);
            if (frame.WrittenCount > MessageCodec.MaxFrameBytes)
            {
                throw new InvalidDataException("Frame exceeds the protocol limit.");
            }

            if (!result.EndOfMessage)
            {
                continue;
            }

            var isBinary = result.MessageType == WebSocketMessageType.Binary;
            if (MessageCodec.TryDecode(new Frame(isBinary, frame.WrittenMemory)) is { } message)
            {
                MessageReceived?.Invoke(message);
            }

            frame.ResetWrittenCount();
        }
    }

    private static string? BearerToken(HttpRequest request)
    {
        const string scheme = "Bearer ";
        var header = request.Headers.Authorization.ToString();
        return header.StartsWith(scheme, StringComparison.Ordinal) ? header[scheme.Length..] : null;
    }
}
