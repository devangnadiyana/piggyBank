package uk.piggybank.briefing;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;

/** Today's briefing on demand, for the app's home screen. */
@RestController
public class BriefingController {

    public record BriefingView(String text) {
    }

    private final BriefingService briefings;

    public BriefingController(BriefingService briefings) {
        this.briefings = briefings;
    }

    @GetMapping("/api/briefing")
    public BriefingView today(@AuthenticationPrincipal Jwt token) {
        return new BriefingView(briefings.compose(Me.id(token)));
    }
}
