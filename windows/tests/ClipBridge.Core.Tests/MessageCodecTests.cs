using ClipBridge.Core.Protocol;

namespace ClipBridge.Core.Tests;

public class MessageCodecTests
{
    [Fact]
    public void Encode_writes_type_discriminator_and_camel_case_fields()
    {
        Assert.Equal("""{"type":"clip","text":"oi"}""", MessageCodec.Encode(new ClipMessage("oi")));
    }

    [Theory]
    [InlineData("""{"type":"clip","text":"olá"}""")]
    [InlineData("""{"text":"olá","type":"clip"}""")]
    public void TryDecode_reads_clip_regardless_of_field_order(string json)
    {
        Assert.Equal(new ClipMessage("olá"), MessageCodec.TryDecode(json));
    }

    [Fact]
    public void TryDecode_reads_hello()
    {
        Assert.Equal(new HelloMessage("Pixel 8"), MessageCodec.TryDecode("""{"type":"hello","name":"Pixel 8"}"""));
    }

    [Theory]
    [InlineData("""{"type":"files","count":2}""")]
    [InlineData("""{"text":"no type"}""")]
    [InlineData("not json")]
    public void TryDecode_returns_null_for_unknown_or_malformed_frames(string json)
    {
        Assert.Null(MessageCodec.TryDecode(json));
    }
}
