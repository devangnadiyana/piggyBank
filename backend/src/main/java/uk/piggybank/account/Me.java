package uk.piggybank.account;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * Reads "who is calling" from the checked login token. Every controller gets the token through
 * @AuthenticationPrincipal, and this turns its subject back into an account id.
 */
public final class Me {

    private Me() {
    }

    public static UUID id(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
