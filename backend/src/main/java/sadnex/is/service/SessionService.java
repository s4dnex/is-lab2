package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sadnex.is.config.JwtProperties;
import sadnex.is.entity.RefreshToken;
import sadnex.is.repository.RefreshTokenRepository;
import sadnex.is.repository.UserRepository;
import sadnex.is.security.JwtService;
import sadnex.is.security.Tokens;
import sadnex.is.security.UserPrincipal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {
    private static final int SECRET_BYTES = 32;

    private final SecureRandom random = new SecureRandom();

    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final JwtService accessTokens;
    private final JwtProperties properties;

    @Transactional
    public Tokens open(UserPrincipal principal) {
        RefreshToken session = new RefreshToken();
        session.setUser(users.getReferenceById(principal.getId()));
        session.setCreatedAt(Instant.now());
        return issue(session, principal);
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Optional<Tokens> renew(String refreshToken) {
        RefreshToken session = getId(refreshToken).flatMap(refreshTokens::findById).orElse(null);
        if (session == null || session.getExpiresAt().isBefore(Instant.now())) {
            return Optional.empty();
        }
        if (!session.getTokenHash().equals(hash(getSecret(refreshToken)))) {
            log.warn("A used refresh token of user {} was presented, the session is revoked",
                    session.getUser().getId());
            refreshTokens.delete(session);
            return Optional.empty();
        }
        return Optional.of(issue(session, UserPrincipal.of(session.getUser())));
    }

    @Transactional
    public void close(String refreshToken) {
        getId(refreshToken).ifPresent(refreshTokens::revoke);
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS)
    @Transactional
    public void deleteExpired() {
        refreshTokens.deleteExpired(Instant.now());
    }

    private Tokens issue(RefreshToken session, UserPrincipal principal) {
        byte[] bytes = new byte[SECRET_BYTES];
        random.nextBytes(bytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setTokenHash(hash(secret));
        session.setExpiresAt(Instant.now().plus(properties.refreshLifetime()));
        refreshTokens.saveAndFlush(session);
        return new Tokens(accessTokens.issue(principal), session.getId() + "." + secret);
    }

    private static Optional<UUID> getId(String refreshToken) {
        try {
            return Optional.of(UUID.fromString(refreshToken.substring(0, Math.max(0, refreshToken.indexOf('.')))));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String getSecret(String refreshToken) {
        return refreshToken.substring(refreshToken.indexOf('.') + 1);
    }

    private static String hash(String secret) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
