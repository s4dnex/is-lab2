package sadnex.is.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;
import sadnex.is.config.JwtProperties;

import java.time.Duration;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TokenCookies {
    private static final String ACCESS = "access_token";
    private static final String ACCESS_PATH = "/";
    private static final String REFRESH = "refresh_token";
    private static final String REFRESH_PATH = "/api/sessions";

    private final JwtProperties properties;

    public Optional<String> getAccessToken(HttpServletRequest request) {
        return read(ACCESS, request);
    }

    public Optional<String> getRefreshToken(HttpServletRequest request) {
        return read(REFRESH, request);
    }

    public HttpHeaders create(Tokens tokens, HttpServletRequest request) {
        return headers(
                cookie(ACCESS, tokens.accessToken(), ACCESS_PATH, properties.accessLifetime(), request),
                cookie(REFRESH, tokens.refreshToken(), REFRESH_PATH, properties.refreshLifetime(), request)
        );
    }

    public HttpHeaders expired(HttpServletRequest request) {
        return headers(
                cookie(ACCESS, "", ACCESS_PATH, Duration.ZERO, request),
                cookie(REFRESH, "", REFRESH_PATH, Duration.ZERO, request)
        );
    }

    private static Optional<String> read(String name, HttpServletRequest request) {
        return Optional.ofNullable(WebUtils.getCookie(request, name)).map(Cookie::getValue);
    }

    private static HttpHeaders headers(ResponseCookie... cookies) {
        HttpHeaders headers = new HttpHeaders();
        for (ResponseCookie cookie : cookies) {
            headers.add(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        return headers;
    }

    private static ResponseCookie cookie(String name, String value, String path, Duration maxAge,
                                         HttpServletRequest request) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Strict")
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
