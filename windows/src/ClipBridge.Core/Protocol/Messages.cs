using System.Security.Cryptography;
using System.Text;
using System.Text.Json.Serialization;

namespace ClipBridge.Core.Protocol;

/// <summary>
/// A protocol message (see docs/protocol.md). Images travel as binary frames; every other message is
/// JSON with a <c>type</c> discriminator.
/// </summary>
[JsonPolymorphic(TypeDiscriminatorPropertyName = "type")]
[JsonDerivedType(typeof(HelloMessage), "hello")]
[JsonDerivedType(typeof(ClipMessage), "clip")]
public abstract record ProtocolMessage;

/// <summary>First message from the phone after it connects.</summary>
public sealed record HelloMessage(string Name) : ProtocolMessage;

/// <summary>Something a clipboard holds that is synced, in either direction.</summary>
public abstract record ClipboardContent : ProtocolMessage
{
    /// <summary>Whether it is non-empty and within the protocol limits.</summary>
    public abstract bool IsSyncable();

    /// <summary>Identifies the content cheaply, to recognize it when it comes back.</summary>
    public abstract string Fingerprint();
}

/// <summary>New clipboard text.</summary>
public sealed record ClipMessage(string Text) : ClipboardContent
{
    public override bool IsSyncable() =>
        Text.Length > 0 && Encoding.UTF8.GetByteCount(Text) <= MessageCodec.MaxTextBytes;

    public override string Fingerprint() => $"text:{Text}";
}

/// <summary>A new clipboard image: the bytes of a PNG or JPEG file.</summary>
public sealed record ImageMessage(byte[] Bytes) : ClipboardContent
{
    public ImageFormat? Format => ImageFormats.Detect(Bytes);

    public override bool IsSyncable() => Format is not null && Bytes.Length <= MessageCodec.MaxImageBytes;

    public override string Fingerprint() => $"image:{Convert.ToHexString(SHA256.HashData(Bytes))}";
}
