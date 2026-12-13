package uk.piggybank.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * Who may call what.
 *
 * Signing up, logging in and the health check are open. Everything else needs a valid login
 * token in the Authorization header ("Bearer eyJ..."), checked on every request. There are no
 * server-side sessions and no cookies, which is why CSRF protection (a defence for cookie logins)
 * is switched off.
 */
@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    public SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // Spring sends some errors on to /error; it must stay reachable, or a 400 turns into a 401.
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                // "Resource server" is the standard name for an API that accepts bearer tokens.
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .build();
    }

    /** Hashes passwords with bcrypt, and can still read older hashes if the default ever changes. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * The key that signs and checks login tokens (HMAC-SHA256).
     *
     * It comes from piggybank.jwt.secret. Without one, a random key is made at start-up: fine
     * on a laptop, but every login ends when the app restarts, so a host must set the secret.
     */
    @Bean
    public SecretKey jwtKey(@Value("${piggybank.jwt.secret:}") String secret) {
        byte[] bytes;
        if (secret == null || secret.isBlank()) {
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            log.warn("No PIGGYBANK_JWT_SECRET set: using a random key, so logins end when the app restarts.");
        } else {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                // HS256 needs a key of at least 256 bits; a short one would be easy to guess.
                throw new IllegalStateException("PIGGYBANK_JWT_SECRET must be at least 32 characters long.");
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /** Signs new tokens. The algorithm is set explicitly, so it always matches the decoder below. */
    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return NimbusJwtEncoder.withSecretKey(jwtKey).algorithm(MacAlgorithm.HS256).build();
    }

    /** Checks the signature and the expiry time of every token that comes in. */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtKey) {
        return NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
