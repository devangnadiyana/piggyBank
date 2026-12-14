package uk.piggybank.finance;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The money page: read it now, and see how the last read went. piggyBank only ever reads it. */
@RestController
@RequestMapping("/api/money")
public class FinanceController {

    public record SyncStatusView(boolean connected, String source, Instant syncedAt, int rowsRead, List<String> warnings,
                                 String problem) {
    }

    private final FinanceOwner owner;
    private final FinanceSyncService sync;

    public FinanceController(FinanceOwner owner, FinanceSyncService sync) {
        this.owner = owner;
        this.sync = sync;
    }

    /** Reads the money page now, instead of waiting for the next scheduled read. */
    @PostMapping("/sync")
    public FinanceSyncService.SyncResult syncNow(@AuthenticationPrincipal Jwt token) {
        UUID me = Me.id(token);
        owner.require(me);
        return sync.sync(me);
    }

    @GetMapping("/sync")
    public SyncStatusView lastSync(@AuthenticationPrincipal Jwt token) {
        UUID me = Me.id(token);
        FinanceSync last = sync.lastSync(me);
        if (last == null) {
            return new SyncStatusView(owner.is(me), null, null, 0, List.of(), null);
        }
        return new SyncStatusView(owner.is(me), last.getSource(), last.getSyncedAt(), last.getRowsRead(),
                last.getWarnings(), last.getProblem());
    }
}
