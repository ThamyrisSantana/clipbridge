using System.Text.Json;
using System.Text.Json.Serialization;

namespace ClipBridge.Core.Protocol;

public static class MessageCodec
{
    /// <summary>Largest clipboard text that is synced, in UTF-8 bytes.</summary>
    public const int MaxTextBytes = 1024 * 1024;

    /// <summary>Largest accepted frame: the text plus room for JSON escaping.</summary>
    public const int MaxFrameBytes = 6 * MaxTextBytes + 1024;

    public static string Encode(ProtocolMessage message) =>
        JsonSerializer.Serialize(message, ProtocolJsonContext.Default.ProtocolMessage);

    /// <summary>Decodes a frame, or returns null for malformed JSON and unknown message types.</summary>
    public static ProtocolMessage? TryDecode(string json)
    {
        try
        {
            return JsonSerializer.Deserialize(json, ProtocolJsonContext.Default.ProtocolMessage);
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
