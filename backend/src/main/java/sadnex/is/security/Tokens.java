package sadnex.is.security;

public record Tokens(String accessToken, String refreshToken) {
    @Override
    public String toString() {
        return "Tokens[]";
    }
}
