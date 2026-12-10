using System.Text.Json.Serialization;

namespace ClipBridge.Core.Protocol;

/// <summary>A protocol message; serialized as JSON with a <c>type</c> discriminator (see docs/protocol.md).</summary>
[JsonPolymorphic(TypeDiscriminatorPropertyName = "type")]
[JsonDerivedType(typeof(HelloMessage), "hello")]
[JsonDerivedType(typeof(ClipMessage), "clip")]
public abstract record ProtocolMessage;

/// <summary>First message from the phone after it connects.</summary>
public sealed record HelloMessage(string Name) : ProtocolMessage;

/// <summary>New clipboard text, in either direction.</summary>
public sealed record ClipMessage(string Text) : ProtocolMessage;
