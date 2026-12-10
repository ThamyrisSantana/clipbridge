using System.Text;
using ClipBridge.Core.Protocol;

namespace ClipBridge.Core.Tests;

public class MessageCodecTests
{
    private static readonly byte[] Png = [0x89, (byte)'P', (byte)'N', (byte)'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3];

    [Fact]
    public void Encode_writes_json_text_with_type_discriminator_and_camel_case_fields()
    {
        var frame = MessageCodec.Encode(new ClipMessage("oi"));

        Assert.False(frame.IsBinary);
        Assert.Equal("""{"type":"clip","text":"oi"}""", Encoding.UTF8.GetString(frame.Payload.Span));
    }

    [Fact]
    public void Encode_writes_images_as_raw_binary()
    {
        var frame = MessageCodec.Encode(new ImageMessage(Png));

        Assert.True(frame.IsBinary);
        Assert.Equal(Png, frame.Payload.ToArray());
    }

    [Theory]
    [InlineData("""{"type":"clip","text":"olá"}""")]
    [InlineData("""{"text":"olá","type":"clip"}""")]
    public void TryDecode_reads_clip_regardless_of_field_order(string json)
    {
        Assert.Equal(new ClipMessage("olá"), MessageCodec.TryDecode(Text(json)));
    }

    [Fact]
    public void TryDecode_reads_hello()
    {
        Assert.Equal(new HelloMessage("Pixel 8"), MessageCodec.TryDecode(Text("""{"type":"hello","name":"Pixel 8"}""")));
    }

    [Theory]
    [InlineData("""{"type":"files","count":2}""")]
    [InlineData("""{"text":"no type"}""")]
    [InlineData("not json")]
    public void TryDecode_returns_null_for_unknown_or_malformed_frames(string json)
    {
        Assert.Null(MessageCodec.TryDecode(Text(json)));
    }

    [Fact]
    public void TryDecode_reads_binary_frames_as_images()
    {
        var image = Assert.IsType<ImageMessage>(MessageCodec.TryDecode(new Frame(IsBinary: true, Png)));

        Assert.Equal(Png, image.Bytes);
        Assert.Equal(ImageFormat.Png, image.Format);
    }

    [Fact]
    public void TryDecode_returns_null_for_binary_frames_that_are_not_png_or_jpeg()
    {
        Assert.Null(MessageCodec.TryDecode(new Frame(IsBinary: true, "GIF89a"u8.ToArray())));
    }

    private static Frame Text(string json) => new(IsBinary: false, Encoding.UTF8.GetBytes(json));
}
