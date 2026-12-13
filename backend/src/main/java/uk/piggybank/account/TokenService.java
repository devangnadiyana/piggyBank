package uk.piggybank.account;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Makes login tokens.
 *
 * A token is a JWT: a small piece of JSON saying "this is account X, valid until Y", plus a
 * signature made with a secret key only the server knows. The phone sends it with every request.
 * The server checks the signature instead of looking anything up, so a forged or edited token is
 * rejected, and no login state is kept on the server.
 */
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final Clock clock;
    private final Duration lifetime;

    public TokenService(JwtEncoder encoder, Clock clock,
                        @Value("${piggybank.jwt.lifetime:P7D}") Duration lifetime) {
        this.encoder = encoder;
        this.clock = clock;
        this.lifetime = lifetime;
    }

    public String issue(Account account) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("piggybank")
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .subject(account.getId().toString())   // "sub": whose token this is
                .claim("name", account.getDisplayName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
