namespace ClipBridge.Desktop.UI;

/// <summary>Text the user sees (pt-BR).</summary>
internal static class UiText
{
    public const string AppName = "ClipBridge";
    public const string StatusWaiting = "Aguardando o celular";
    public const string PairPhone = "Parear celular…";
    public const string UnpairPhone = "Desparear celular";

    public const string UnpairConfirmation =
        "O celular pareado será desconectado e só volta a se conectar escaneando um novo código de pareamento.";
    public const string StartWithWindows = "Iniciar com o Windows";
    public const string Exit = "Sair";
    public const string PairingTitle = "Parear celular";

    public static string StatusConnected(string phoneName) => $"Conectado: {phoneName}";

    public static string PairingHint(string pcName) =>
        "No app ClipBridge do celular, toque em \"Parear com o PC\" e aponte a câmera para o código." +
        $"{Environment.NewLine}O celular e o {pcName} precisam estar na mesma rede Wi-Fi.";

    public static string PortInUse(int port) =>
        $"Não foi possível usar a porta {port}. Outro programa pode estar usando essa porta.";
}
