using System.Text;
using ClipBridge.Core.Protocol;

namespace ClipBridge.Core.Sync;

/// <summary>
/// Decides which local clipboard changes are sent to the peer. Writing received text to the
/// clipboard fires a local change too; remembering the last synced text keeps it from bouncing back.
/// </summary>
public sealed class ClipboardEchoGuard
{
    private readonly Lock _gate = new();
    private string? _lastSynced;

    /// <summary>Returns true, and remembers the text, when a local change should go to the peer.</summary>
    public bool ShouldSend(string text)
    {
        if (string.IsNullOrEmpty(text) || Encoding.UTF8.GetByteCount(text) > MessageCodec.MaxTextBytes)
        {
            return false;
        }

        lock (_gate)
        {
            if (text == _lastSynced)
            {
                return false;
            }

            _lastSynced = text;
            return true;
        }
    }

    /// <summary>Records text that came from the peer, so its echo is not sent back.</summary>
    public void MarkReceived(string text)
    {
        lock (_gate)
        {
            _lastSynced = text;
        }
    }
}
