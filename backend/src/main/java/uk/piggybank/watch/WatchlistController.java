package uk.piggybank.watch;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;
import uk.piggybank.money.Amounts;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/watchlist")
public class WatchlistController {

    /** targetPrice is optional: "1.20" means "tell me when it is £1.20 or less". */
    public record WatchRequest(@NotBlank @Size(max = 200) String productName, String targetPrice) {
    }

    private final WatchlistService watchlist;

    public WatchlistController(WatchlistService watchlist) {
        this.watchlist = watchlist;
    }

    @GetMapping
    public List<WatchlistService.WatchView> list(@AuthenticationPrincipal Jwt token) {
        return watchlist.list(Me.id(token));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WatchlistService.WatchView watch(@AuthenticationPrincipal Jwt token, @Valid @RequestBody WatchRequest request) {
        var target = request.targetPrice() == null || request.targetPrice().isBlank()
                ? null : Amounts.notNegative("targetPrice", request.targetPrice());
        return watchlist.watch(Me.id(token), request.productName(), target);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unwatch(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        watchlist.unwatch(Me.id(token), id);
    }
}
