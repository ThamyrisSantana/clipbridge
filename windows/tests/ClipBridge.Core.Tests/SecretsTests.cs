using ClipBridge.Core.Security;

namespace ClipBridge.Core.Tests;

public class SecretsTests
{
    [Fact]
    public void NewToken_is_url_safe_and_unique()
    {
        var token = Secrets.NewToken();

        Assert.Equal(43, token.Length);
        Assert.DoesNotContain(token, c => c is '+' or '/' or '=');
        Assert.NotEqual(token, Secrets.NewToken());
    }

    [Theory]
    [InlineData("secret", true)]
    [InlineData("Secret", false)]
    [InlineData("", false)]
    [InlineData(null, false)]
    public void TokenMatches_requires_exact_token(string? presented, bool expected)
    {
        Assert.Equal(expected, Secrets.TokenMatches("secret", presented));
    }
}
