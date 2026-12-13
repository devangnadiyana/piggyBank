package uk.piggybank.transport;

import uk.piggybank.money.Money;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Works out the cheapest way to pay for a week of bus trips.
 *
 * Two strategies are compared:
 *   - pay day by day: for each day, the cheapest of singles, returns (plus a single for an odd
 *     trip) or a day ticket;
 *   - one week ticket.
 * Whichever totals less wins; on a tie, paying day by day wins, because nothing is paid up front.
 *
 * Plain arithmetic with no database and no Spring, so every rule can be tested in milliseconds.
 * It assumes every fare given works on every trip, so give it the fares of the operator you use.
 */
public final class CheapestTicket {

    private CheapestTicket() {
    }

    public record Fare(String name, FareKind kind, Money price) {
    }

    /** How one day is paid for: "2 singles", "Day ticket", "1 return + 1 single". */
    public record DayChoice(DayOfWeek day, int trips, String tickets, Money cost) {
    }

    /**
     * @param total       what the week costs with the cheapest strategy
     * @param weekTicket  the week ticket to buy, or null when paying day by day is cheaper
     * @param days        how each day is paid for when paying day by day (empty with a week ticket)
     * @param allSingles  what the week would cost in singles, for comparison; null without a single fare
     */
    public record Plan(int trips, Money total, Fare weekTicket, List<DayChoice> days, Money allSingles) {

        /** How much the plan saves against paying for every trip with a single. */
        public Money savingAgainstSingles() {
            return allSingles == null ? null : allSingles.minus(total);
        }

        public String describe() {
            if (trips == 0) {
                return "No bus trips planned this week.";
            }
            StringBuilder text = new StringBuilder();
            if (weekTicket != null) {
                text.append("Cheapest: one week ticket (").append(weekTicket.name()).append(", ").append(total)
                        .append(") for your ").append(trips).append(" trips.");
            } else {
                text.append("Cheapest: pay day by day, ").append(total).append(" for your ").append(trips).append(" trips (");
                for (int i = 0; i < days.size(); i++) {
                    DayChoice day = days.get(i);
                    if (i > 0) {
                        text.append("; ");
                    }
                    text.append(day.day().getDisplayName(TextStyle.SHORT, Locale.UK)).append(": ").append(day.tickets());
                }
                text.append(").");
            }
            Money saving = savingAgainstSingles();
            if (saving != null && saving.isPositive()) {
                text.append(" That is ").append(saving).append(" less than paying singles (").append(allSingles).append(").");
            }
            return text.toString();
        }
    }

    /**
     * @param tripsMondayToSunday seven numbers, Monday first
     * @param fares               every ticket on offer; more than one of a kind is fine (the cheapest is used)
     * @throws IllegalArgumentException when there are trips but no fare that can pay for them
     */
    public static Plan plan(int[] tripsMondayToSunday, List<Fare> fares) {
        if (tripsMondayToSunday.length != 7) {
            throw new IllegalArgumentException("A week has 7 days");
        }
        for (int dayTrips : tripsMondayToSunday) {
            if (dayTrips < 0) {
                throw new IllegalArgumentException("Trips cannot be negative");
            }
        }
        int trips = sum(tripsMondayToSunday);
        Optional<Fare> single = cheapest(fares, FareKind.SINGLE);
        Money allSingles = single.map(fare -> fare.price().times(trips)).orElse(null);
        if (trips == 0) {
            return new Plan(0, Money.ZERO, null, List.of(), allSingles);
        }

        Optional<Fare> returnFare = cheapest(fares, FareKind.RETURN);
        Optional<Fare> dayFare = cheapest(fares, FareKind.DAY);
        Optional<Fare> weekFare = cheapest(fares, FareKind.WEEK);

        // Strategy 1: the cheapest way to pay for each day, added up. Null if some day cannot be paid for.
        List<DayChoice> days = new ArrayList<>();
        Money dayByDay = Money.ZERO;
        for (DayOfWeek day : DayOfWeek.values()) {
            int dayTrips = tripsMondayToSunday[day.getValue() - 1];
            if (dayTrips == 0) {
                continue;
            }
            Optional<DayChoice> best = cheapestDay(day, dayTrips, single, returnFare, dayFare);
            if (best.isEmpty()) {
                dayByDay = null;
                break;
            }
            days.add(best.get());
            dayByDay = dayByDay.plus(best.get().cost());
        }

        // Strategy 2: one week ticket. It wins only if it is strictly cheaper.
        if (weekFare.isPresent() && (dayByDay == null || weekFare.get().price().isLessThan(dayByDay))) {
            return new Plan(trips, weekFare.get().price(), weekFare.get(), List.of(), allSingles);
        }
        if (dayByDay == null) {
            throw new IllegalArgumentException("Add a single, return, day or week ticket price to work out the cheapest option.");
        }
        return new Plan(trips, dayByDay, null, List.copyOf(days), allSingles);
    }

    private static Optional<DayChoice> cheapestDay(DayOfWeek day, int trips, Optional<Fare> single,
                                                   Optional<Fare> returnFare, Optional<Fare> dayFare) {
        List<DayChoice> options = new ArrayList<>();
        single.ifPresent(fare -> options.add(new DayChoice(day, trips, count(trips, "single"), fare.price().times(trips))));
        returnFare.ifPresent(ret -> {
            int returns = trips / 2;
            boolean odd = trips % 2 == 1;
            if (!odd) {
                options.add(new DayChoice(day, trips, count(returns, "return"), ret.price().times(returns)));
            } else if (single.isPresent()) {
                Money cost = ret.price().times(returns).plus(single.get().price());
                String tickets = returns == 0 ? "1 single" : count(returns, "return") + " + 1 single";
                options.add(new DayChoice(day, trips, tickets, cost));
            } else {
                // No single on offer: the odd trip needs a whole return.
                options.add(new DayChoice(day, trips, count(returns + 1, "return"), ret.price().times(returns + 1)));
            }
        });
        dayFare.ifPresent(fare -> options.add(new DayChoice(day, trips, "Day ticket", fare.price())));
        return options.stream().min(Comparator.comparing(DayChoice::cost));
    }

    private static Optional<Fare> cheapest(List<Fare> fares, FareKind kind) {
        return fares.stream()
                .filter(fare -> fare.kind() == kind)
                .min(Comparator.comparing(Fare::price));
    }

    private static String count(int number, String ticket) {
        return number + " " + ticket + (number == 1 ? "" : "s");
    }

    private static int sum(int[] numbers) {
        int total = 0;
        for (int number : numbers) {
            total += number;
        }
        return total;
    }
}
