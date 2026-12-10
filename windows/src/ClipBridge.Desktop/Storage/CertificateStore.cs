using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;

namespace ClipBridge.Desktop.Storage;

/// <summary>The PC's self-signed TLS certificate. The phone pins its fingerprint when it scans the QR code.</summary>
internal static class CertificateStore
{
    private const string FileName = "certificate.bin";

    public static X509Certificate2 LoadOrCreate(ProtectedStore store)
    {
        var pfx = store.Read(FileName);
        if (pfx is null)
        {
            pfx = CreateSelfSigned();
            store.Write(FileName, pfx);
        }

        // Loading from PFX (rather than using the created certificate directly) gives a key that
        // Windows' TLS stack (SChannel) can use.
        return X509CertificateLoader.LoadPkcs12(pfx, password: null);
    }

    private static byte[] CreateSelfSigned()
    {
        using var key = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var request = new CertificateRequest("CN=ClipBridge", key, HashAlgorithmName.SHA256);
        var now = DateTimeOffset.UtcNow;
        using var certificate = request.CreateSelfSigned(now.AddDays(-1), now.AddYears(20));
        return certificate.Export(X509ContentType.Pfx);
    }
}
