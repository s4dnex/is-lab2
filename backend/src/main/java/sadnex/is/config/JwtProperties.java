package sadnex.is.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        @NotNull @Size(min = 32, message = "must be at least 32 characters long, set it in JWT_SECRET") String secret,
        @NotNull Duration accessLifetime,
        @NotNull Duration refreshLifetime
) {
    @Override
    public String toString() {
        return "JwtProperties[accessLifetime=" + accessLifetime + ", refreshLifetime=" + refreshLifetime + "]";
    }
}
