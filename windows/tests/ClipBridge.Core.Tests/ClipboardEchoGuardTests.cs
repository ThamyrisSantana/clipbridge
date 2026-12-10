using ClipBridge.Core.Protocol;
using ClipBridge.Core.Sync;

namespace ClipBridge.Core.Tests;

public class ClipboardEchoGuardTests
{
    private readonly ClipboardEchoGuard _guard = new();

    [Fact]
    public void Sends_new_text_once()
    {
        Assert.True(_guard.ShouldSend("a"));
        Assert.False(_guard.ShouldSend("a"));
        Assert.True(_guard.ShouldSend("b"));
    }

    [Fact]
    public void Does_not_echo_received_text()
    {
        _guard.MarkReceived("from phone");

        Assert.False(_guard.ShouldSend("from phone"));
    }

    [Fact]
    public void Sends_text_again_after_something_else_was_received()
    {
        Assert.True(_guard.ShouldSend("a"));
        _guard.MarkReceived("b");

        Assert.True(_guard.ShouldSend("a"));
    }

    [Fact]
    public void Skips_empty_and_oversized_text()
    {
        Assert.False(_guard.ShouldSend(""));
        Assert.False(_guard.ShouldSend(new string('x', MessageCodec.MaxTextBytes + 1)));
    }
}
