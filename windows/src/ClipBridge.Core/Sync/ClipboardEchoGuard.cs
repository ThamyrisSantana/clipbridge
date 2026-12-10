using ClipBridge.Core.Protocol;

namespace ClipBridge.Core.Sync;

/// <summary>
/// Decides which local clipboard changes are sent to the peer. Writing received content to the
/// clipboard fires a local change too; remembering the last synced content keeps it from bouncing back.
/// </summary>
public sealed class ClipboardEchoGuard
{
    private readonly Lock _gate = new();
    private string? _lastSynced;

    /// <summary>Returns true, and remembers the content, when a local change should go to the peer.</summary>
    public bool ShouldSend(ClipboardContent content)
    {
        if (!content.IsSyncable())
        {
            return false;
        }

        var fingerprint = content.Fingerprint();
        lock (_gate)
        {
            if (fingerprint == _lastSynced)
            {
                return false;
            }

            _lastSynced = fingerprint;
            return true;
        }
    }

    /// <summary>Records content that came from the peer, so its echo is not sent back.</summary>
    public void MarkReceived(ClipboardContent content)
    {
        var fingerprint = content.Fingerprint();
        lock (_gate)
        {
            _lastSynced = fingerprint;
        }
    }
}
