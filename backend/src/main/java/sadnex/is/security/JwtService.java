package sadnex.is.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import sadnex.is.config.JwtProperties;
import sadnex.is.entity.Role;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class JwtService {
    private static final String USERNAME = "username";
    private static final String ROLE = "role";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final JwtProperties properties;

    public String issue(UserPrincipal principal) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(principal.getId()))
                .claim(USERNAME, principal.getUsername())
                .claim(ROLE, principal.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessLifetime()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public UserPrincipal verify(String token) {
        Jwt jwt = decoder.decode(token);
        return UserPrincipal.of(
                Long.parseLong(jwt.getSubject()),
                jwt.getClaimAsString(USERNAME),
                Role.valueOf(jwt.getClaimAsString(ROLE)));
    }
}
