package uk.piggybank.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The only two addresses anyone can call without a token: sign up and log in. Both answer with a
 * token for the phone to keep.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** @Valid checks these rules before the method runs; a broken rule becomes a 400. */
    public record RegisterRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 200) String password,
            @NotBlank @Size(max = 80) String displayName) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record TokenResponse(String token, AccountView account) {
    }

    private final AccountService accounts;
    private final TokenService tokens;

    public AuthController(AccountService accounts, TokenService tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        Account account = accounts.register(request.email(), request.password(), request.displayName());
        return new TokenResponse(tokens.issue(account), AccountView.of(account));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        Account account = accounts.login(request.email(), request.password());
        return new TokenResponse(tokens.issue(account), AccountView.of(account));
    }
}
