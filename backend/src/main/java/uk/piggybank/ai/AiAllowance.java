package uk.piggybank.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * The app's own spending limit on AI: how many paid model calls it may make in one day.
 *
 * Every real call to the language model goes through spend() first. Once the day's allowance is
 * used up, the app answers 429 ("too many requests") until midnight UTC, so a bug that loops, or
 * a stranger hammering the API, cannot run up a bill. 0 switches the limit off.
 *
 * It counts in memory, so the count restarts with the app. That is fine as a backstop; the real
 * ceiling is the monthly limit set on the provider's own website.
 */
@Service
public class AiAllowance {

    private final int callsPerDay;
    private final Clock clock;
    private LocalDate day;
    private int used;

    public AiAllowance(@Value("${piggybank.ai.calls-per-day:300}") int callsPerDay, Clock clock) {
        this.callsPerDay = callsPerDay;
        this.clock = clock;
    }

    /**
     * Call just before a request that costs money.
     *
     * "synchronized" lets one thread at a time in. Without it, two requests in the same instant
     * could both read used = 299, both write 300, and two calls would be counted as one.
     */
    public synchronized void spend() {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        if (!today.equals(day)) {
            day = today;
            used = 0;
        }
        if (callsPerDay > 0 && used >= callsPerDay) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "piggyBank has used its AI allowance for today. Please try again tomorrow.");
        }
        used++;
    }

    public synchronized int usedToday() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).equals(day) ? used : 0;
    }
}
