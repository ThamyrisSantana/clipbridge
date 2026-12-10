using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace ClipBridge.Core.Protocol;

/// <summary>A WebSocket message: binary frames carry images, text frames carry JSON.</summary>
public sealed record Frame(bool IsBinary, ReadOnlyMemory<byte> Payload);

public static class MessageCodec
{
    /// <summary>Largest clipboard text that is synced, in UTF-8 bytes.</summary>
    public const int MaxTextBytes = 1024 * 1024;

    /// <summary>Largest clipboard image that is synced. OkHttp, on the phone, queues at most 16 MiB.</summary>
    public const int MaxImageBytes = 10 * 1024 * 1024;

    /// <summary>Largest accepted frame. Also fits the largest text, even with every character JSON-escaped.</summary>
    public const int MaxFrameBytes = MaxImageBytes;

    public static Frame Encode(ProtocolMessage message) => message is ImageMessage image
        ? new Frame(IsBinary: true, image.Bytes)
        : new Frame(IsBinary: false, Encoding.UTF8.GetBytes(JsonSerializer.Serialize(message, ProtocolJsonContext.Default.ProtocolMessage)));

    /// <summary>Decodes a frame, or returns null for malformed JSON, unknown types and unsupported images.</summary>
    public static ProtocolMessage? TryDecode(Frame frame)
    {
        if (frame.IsBinary)
        {
            var image = new ImageMessage(frame.Payload.ToArray());
            return image.IsSyncable() ? image : null;
        }

        try
        {
            return JsonSerializer.Deserialize(frame.Payload.Span, ProtocolJsonContext.Default.ProtocolMessage);
        }
        catch (Exception e) when (e is JsonException or NotSupportedException)
        {
            return null;
        }
    }
}

// Kotlin's serializer does not promise to write "type" first, so it may come in any position.
[JsonSourceGenerationOptions(
    PropertyNamingPolicy = JsonKnownNamingPolicy.CamelCase,
    AllowOutOfOrderMetadataProperties = true)]
[JsonSerializable(typeof(ProtocolMessage))]
internal sealed partial class ProtocolJsonContext : JsonSerializerContext;
