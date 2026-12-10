using ClipBridge.Core.Protocol;
using ClipBridge.Core.Sync;

namespace ClipBridge.Core.Tests;

public class ClipboardEchoGuardTests
{
    private readonly ClipboardEchoGuard _guard = new();

    [Fact]
    public void Sends_new_text_once()
    {
        Assert.True(_guard.ShouldSend(new ClipMessage("a")));
        Assert.False(_guard.ShouldSend(new ClipMessage("a")));
        Assert.True(_guard.ShouldSend(new ClipMessage("b")));
    }

    [Fact]
    public void Does_not_echo_received_text()
    {
        _guard.MarkReceived(new ClipMessage("from phone"));

        Assert.False(_guard.ShouldSend(new ClipMessage("from phone")));
    }

    [Fact]
    public void Sends_text_again_after_something_else_was_received()
    {
        Assert.True(_guard.ShouldSend(new ClipMessage("a")));
        _guard.MarkReceived(new ClipMessage("b"));

        Assert.True(_guard.ShouldSend(new ClipMessage("a")));
    }

    [Fact]
    public void Skips_empty_and_oversized_text()
    {
        Assert.False(_guard.ShouldSend(new ClipMessage("")));
        Assert.False(_guard.ShouldSend(new ClipMessage(new string('x', MessageCodec.MaxTextBytes + 1))));
    }

    [Fact]
    public void Does_not_echo_a_received_image_read_back_as_a_new_array()
    {
        _guard.MarkReceived(new ImageMessage(Jpeg(1)));

        Assert.False(_guard.ShouldSend(new ImageMessage(Jpeg(1))));
        Assert.True(_guard.ShouldSend(new ImageMessage(Jpeg(2))));
    }

    [Fact]
    public void Skips_unsupported_and_oversized_images()
    {
        Assert.False(_guard.ShouldSend(new ImageMessage("GIF89a"u8.ToArray())));

        var oversized = new byte[MessageCodec.MaxImageBytes + 1];
        Jpeg(0).CopyTo(oversized, 0);
        Assert.False(_guard.ShouldSend(new ImageMessage(oversized)));
    }

    private static byte[] Jpeg(byte content) => [0xFF, 0xD8, 0xFF, content];
}
