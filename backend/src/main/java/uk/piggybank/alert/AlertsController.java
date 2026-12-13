package uk.piggybank.alert;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The in-app list of alerts, newest first: everything that was pushed, and anything that could not be. */
@RestController
public class AlertsController {

    public record AlertView(UUID id, AlertKind kind, String title, String body, UUID productId,
                            Instant createdAt, boolean pushed) {
        static AlertView of(Alert alert) {
            return new AlertView(alert.getId(), alert.getKind(), alert.getTitle(), alert.getBody(),
                    alert.getProductId(), alert.getCreatedAt(), alert.getSentAt() != null);
        }
    }

    private final AlertService alerts;

    public AlertsController(AlertService alerts) {
        this.alerts = alerts;
    }

    @GetMapping("/api/alerts")
    public List<AlertView> recent(@AuthenticationPrincipal Jwt token) {
        return alerts.recent(Me.id(token)).stream().map(AlertView::of).toList();
    }
}
