using System.Runtime.CompilerServices;
using System.Runtime.InteropServices;

namespace ClipBridge.Desktop.Networking;

/// <summary>
/// Announces <c>clipbridge-&lt;deviceId&gt;._clipbridge._tcp.local</c> through Windows' own mDNS
/// responder (DnsServiceRegister), so the phone finds the PC even after its IP address changes.
/// </summary>
internal sealed unsafe partial class MdnsAdvertiser : IDisposable
{
    public const string ServiceType = "_clipbridge._tcp.local";

    private const uint DnsQueryRequestVersion1 = 1;
    private const uint DnsRequestPending = 9506;

    private readonly DnsServiceRegisterRequest* _request;
    private bool _disposed;

    private MdnsAdvertiser(DnsServiceRegisterRequest* request) => _request = request;

    /// <summary>Returns null when Windows refuses; the phone then falls back to the addresses in the QR code.</summary>
    public static MdnsAdvertiser? TryStart(string deviceId, int port)
    {
        var instance = DnsServiceConstructInstance(
            $"clipbridge-{deviceId}.{ServiceType}", $"{Environment.MachineName}.local",
            null, null, checked((ushort)port), 0, 0, 0, null, null);
        if (instance == 0)
        {
            return null;
        }

        var request = (DnsServiceRegisterRequest*)NativeMemory.AllocZeroed((nuint)sizeof(DnsServiceRegisterRequest));
        request->Version = DnsQueryRequestVersion1;
        request->ServiceInstance = instance;
        request->RegisterCompletionCallback = &OnRegisterComplete;

        if (DnsServiceRegister(request, null) == DnsRequestPending)
        {
            return new MdnsAdvertiser(request);
        }

        DnsServiceFreeInstance(instance);
        NativeMemory.Free(request);
        return null;
    }

    public void Dispose()
    {
        if (_disposed)
        {
            return;
        }

        _disposed = true;
        // Windows keeps reading the request until the deregistration completes asynchronously, so
        // it is not freed here. This runs once, at exit.
        _ = DnsServiceDeRegister(_request, null);
    }

    [UnmanagedCallersOnly(CallConvs = [typeof(CallConvStdcall)])]
    private static void OnRegisterComplete(uint status, nint context, nint instance)
    {
        if (instance != 0)
        {
            DnsServiceFreeInstance(instance);
        }
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct DnsServiceRegisterRequest
    {
        public uint Version;
        public uint InterfaceIndex;
        public nint ServiceInstance;
        public delegate* unmanaged[Stdcall]<uint, nint, nint, void> RegisterCompletionCallback;
        public nint QueryContext;
        public nint Credentials;
        public int UnicastEnabled;
    }

    [LibraryImport("dnsapi.dll", StringMarshalling = StringMarshalling.Utf16)]
    private static partial nint DnsServiceConstructInstance(
        string serviceName, string hostName, uint* ip4, void* ip6, ushort port, ushort priority, ushort weight,
        uint propertiesCount, char** keys, char** values);

    [LibraryImport("dnsapi.dll")]
    private static partial uint DnsServiceRegister(DnsServiceRegisterRequest* request, void* cancel);

    [LibraryImport("dnsapi.dll")]
    private static partial uint DnsServiceDeRegister(DnsServiceRegisterRequest* request, void* cancel);

    [LibraryImport("dnsapi.dll")]
    private static partial void DnsServiceFreeInstance(nint instance);
}
