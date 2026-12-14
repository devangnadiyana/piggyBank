package uk.piggybank.outlook;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.account.Me;
import uk.piggybank.money.Amounts;
import uk.piggybank.money.Money;

import java.time.LocalDate;

/** Where the person's money is heading. Amounts in the answers are strings in pounds, like everywhere else. */
@RestController
@RequestMapping("/api/money")
public class OutlookController {

    public record OutlookView(Outlook outlook, String summary, String cutBack) {
    }

    public record TimeToSpendView(Money amount, Money everydayPerWeek, Long everydayDays, Money withBillsPerWeek,
                                  Long withBillsDays, String summary) {
    }

    public record WhatIfView(String change, Money everydayPerWeekBefore, Money everydayPerWeekAfter,
                             Money safeToSpendBefore, Money safeToSpendAfter, Money balanceIn8WeeksBefore,
                             Money balanceIn8WeeksAfter, LocalDate runsOutBefore, LocalDate runsOutAfter, String summary) {
    }

    private final OutlookService outlooks;

    public OutlookController(OutlookService outlooks) {
        this.outlooks = outlooks;
    }

    @GetMapping("/outlook")
    public OutlookView outlook(@AuthenticationPrincipal Jwt token) {
        Outlook outlook = outlooks.outlook(Me.id(token));
        return new OutlookView(outlook, outlook.describe(), outlook.describeCutbacks());
    }

    /** How long an amount lasts at the usual pace: /api/money/time-to-spend?amount=500 */
    @GetMapping("/time-to-spend")
    public TimeToSpendView timeToSpend(@AuthenticationPrincipal Jwt token, @RequestParam String amount) {
        Money money = Amounts.notNegative("amount", amount);
        TimeToSpend result = outlooks.timeToSpend(Me.id(token), money);
        return new TimeToSpendView(result.amount(), result.everydayPerWeek(), result.everydayDays(),
                result.withBillsPerWeek(), result.withBillsDays(), result.describe());
    }

    /**
     * What a change would do: /api/money/what-if?cut=Eating%20out&percent=50, or
     * /api/money/what-if?spend=120.00 for a one-off spend today.
     */
    @GetMapping("/what-if")
    public WhatIfView whatIf(@AuthenticationPrincipal Jwt token,
                             @RequestParam(required = false) String cut,
                             @RequestParam(defaultValue = "25") int percent,
                             @RequestParam(required = false) String spend) {
        boolean cutting = cut != null && !cut.isBlank();
        Money oneOff = spend == null || spend.isBlank() ? Money.ZERO : Amounts.notNegative("spend", spend);
        if (!cutting && oneOff.isZero()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Say what to change: cut (a category) or spend (an amount).");
        }
        if (percent < 0 || percent > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "percent must be between 0 and 100.");
        }
        WhatIf result;
        try {
            result = outlooks.whatIf(Me.id(token), new Adjustment(cutting ? cut.strip() : null, cutting ? percent : 0, oneOff));
        } catch (IllegalArgumentException unknownCategory) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, unknownCategory.getMessage());
        }
        return new WhatIfView(result.change(), result.before().spending().perWeek(), result.after().spending().perWeek(),
                result.before().untilPay().safeToSpend(), result.after().untilPay().safeToSpend(),
                result.before().projection().endBalance(), result.after().projection().endBalance(),
                result.before().projection().runsOutOn(), result.after().projection().runsOutOn(), result.describe());
    }
}
