package uk.piggybank.spending;

import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds spends that reached piggyBank twice: once logged on the money page, and again as a
 * receipt photo or a spend typed into the app.
 *
 * Two spends are the same when the amounts are identical to the penny and the dates are at most
 * a day apart (a shop logged the next morning still matches). Each logged spend matches at most
 * one app spend, and the closest dates pair up first.
 */
public final class SpendMatcher {

    /** A spend, identified by a key that is unique among its kind. */
    public record Spend(String key, LocalDate on, Money amount) {
    }

    private static final long MOST_DAYS_APART = 1;

    private SpendMatcher() {
    }

    /** @return the keys of the app spends that are already logged, and so must not be counted again */
    public static Set<String> alreadyLogged(List<Spend> appSpends, List<Spend> loggedSpends) {
        record Pair(Spend app, Spend logged, long daysApart) {
        }
        List<Pair> pairs = new ArrayList<>();
        for (Spend app : appSpends) {
            for (Spend logged : loggedSpends) {
                long apart = Math.abs(ChronoUnit.DAYS.between(app.on(), logged.on()));
                if (app.amount().equals(logged.amount()) && apart <= MOST_DAYS_APART) {
                    pairs.add(new Pair(app, logged, apart));
                }
            }
        }
        pairs.sort(Comparator.comparingLong(Pair::daysApart));

        Set<String> matchedApp = new HashSet<>();
        Set<String> matchedLogged = new HashSet<>();
        for (Pair pair : pairs) {
            if (!matchedApp.contains(pair.app().key()) && !matchedLogged.contains(pair.logged().key())) {
                matchedApp.add(pair.app().key());
                matchedLogged.add(pair.logged().key());
            }
        }
        return matchedApp;
    }
}
