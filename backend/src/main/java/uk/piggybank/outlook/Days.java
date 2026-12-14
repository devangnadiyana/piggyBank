package uk.piggybank.outlook;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Dates the way people say them: "Sun 28 Dec", with the year only when it is not this year. */
final class Days {

    private static final DateTimeFormatter THIS_YEAR = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK);
    private static final DateTimeFormatter OTHER_YEAR = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK);

    private Days() {
    }

    static String say(LocalDate date, LocalDate today) {
        return date.format(date.getYear() == today.getYear() ? THIS_YEAR : OTHER_YEAR);
    }

    /** "3 days", "1 day", "2 weeks and 3 days". */
    static String length(long days) {
        if (days < 14) {
            return days + (days == 1 ? " day" : " days");
        }
        long weeks = days / 7;
        long rest = days % 7;
        return weeks + " weeks" + (rest == 0 ? "" : " and " + rest + (rest == 1 ? " day" : " days"));
    }
}
