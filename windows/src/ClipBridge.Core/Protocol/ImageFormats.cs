namespace ClipBridge.Core.Protocol;

public enum ImageFormat
{
    Png,
    Jpeg,
}

public static class ImageFormats
{
    private static ReadOnlySpan<byte> PngSignature => [0x89, (byte)'P', (byte)'N', (byte)'G', 0x0D, 0x0A, 0x1A, 0x0A];

    private static ReadOnlySpan<byte> JpegSignature => [0xFF, 0xD8, 0xFF];

    /// <summary>Recognizes the formats the protocol accepts by their file signature.</summary>
    public static ImageFormat? Detect(ReadOnlySpan<byte> bytes) =>
        bytes.StartsWith(PngSignature) ? ImageFormat.Png
        : bytes.StartsWith(JpegSignature) ? ImageFormat.Jpeg
        : null;
}
