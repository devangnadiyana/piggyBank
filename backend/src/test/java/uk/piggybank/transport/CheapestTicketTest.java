package uk.piggybank.transport;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import java.time.DayOfWeek;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheapestTicketTest {

    private static final CheapestTicket.Fare SINGLE = new CheapestTicket.Fare("Single", FareKind.SINGLE, Money.parse("2.00"));
    private static final CheapestTicket.Fare RETURN = new CheapestTicket.Fare("Return", FareKind.RETURN, Money.parse("3.50"));
    private static final CheapestTicket.Fare DAY = new CheapestTicket.Fare("Day", FareKind.DAY, Money.parse("4.50"));
    private static final CheapestTicket.Fare WEEK = new CheapestTicket.Fare("Week", FareKind.WEEK, Money.parse("18.00"));

    @Test
    void aWeekdayCommuterIsBestOffWithReturns() {
        // Two trips a day, Monday to Friday: 10 singles = £20, 5 returns = £17.50, week = £18.00.
        // Returns win: £17.50 is less than the week ticket.
        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{2, 2, 2, 2, 2, 0, 0}, List.of(SINGLE, RETURN, DAY, WEEK));

        assertThat(plan.total()).isEqualTo(Money.parse("17.50"));
        assertThat(plan.weekTicket()).isNull();
        assertThat(plan.days()).hasSize(5).allSatisfy(day -> assertThat(day.tickets()).isEqualTo("1 return"));
        assertThat(plan.allSingles()).isEqualTo(Money.parse("20.00"));
        assertThat(plan.savingAgainstSingles()).isEqualTo(Money.parse("2.50"));
    }

    @Test
    void theWeekTicketWinsWhenItIsStrictlyCheaper() {
        // Three trips a day, six days: day tickets would be 6 x £4.50 = £27, the week ticket £18.
        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{3, 3, 3, 3, 3, 3, 0}, List.of(SINGLE, RETURN, DAY, WEEK));

        assertThat(plan.weekTicket()).isEqualTo(WEEK);
        assertThat(plan.total()).isEqualTo(Money.parse("18.00"));
        assertThat(plan.days()).isEmpty();
        assertThat(plan.describe()).contains("one week ticket").contains("£18.00 less than paying singles (£36.00)");
    }

    @Test
    void onATieTheWeekTicketLosesBecauseNothingIsPaidUpFront() {
        CheapestTicket.Fare week = new CheapestTicket.Fare("Week", FareKind.WEEK, Money.parse("17.50"));

        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{2, 2, 2, 2, 2, 0, 0}, List.of(SINGLE, RETURN, week));

        assertThat(plan.weekTicket()).isNull();
        assertThat(plan.total()).isEqualTo(Money.parse("17.50"));
    }

    @Test
    void anOddTripIsCoveredByAReturnAndASingle() {
        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{3, 0, 0, 0, 0, 0, 0}, List.of(SINGLE, RETURN));

        assertThat(plan.days()).singleElement().satisfies(day -> {
            assertThat(day.day()).isEqualTo(DayOfWeek.MONDAY);
            assertThat(day.tickets()).isEqualTo("1 return + 1 single");
            assertThat(day.cost()).isEqualTo(Money.parse("5.50"));
        });
    }

    @Test
    void aBusyDayIsCheaperWithADayTicket() {
        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{0, 0, 0, 0, 0, 4, 0}, List.of(SINGLE, RETURN, DAY));

        assertThat(plan.days()).singleElement().satisfies(day -> {
            assertThat(day.tickets()).isEqualTo("Day ticket");
            assertThat(day.cost()).isEqualTo(Money.parse("4.50"));
        });
    }

    @Test
    void theCheapestOfSeveralFaresOfOneKindIsUsed() {
        CheapestTicket.Fare cheaperSingle = new CheapestTicket.Fare("Capped single", FareKind.SINGLE, Money.parse("1.00"));

        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{1, 0, 0, 0, 0, 0, 0}, List.of(SINGLE, cheaperSingle));

        assertThat(plan.total()).isEqualTo(Money.parse("1.00"));
    }

    @Test
    void onlyAWeekTicketOnOfferStillGivesAnAnswer() {
        CheapestTicket.Plan plan = CheapestTicket.plan(new int[]{1, 1, 0, 0, 0, 0, 0}, List.of(WEEK));

        assertThat(plan.weekTicket()).isEqualTo(WEEK);
        assertThat(plan.allSingles()).isNull();
    }

    @Test
    void noTripsCostNothing() {
        CheapestTicket.Plan plan = CheapestTicket.plan(new int[7], List.of(SINGLE));

        assertThat(plan.total()).isEqualTo(Money.ZERO);
        assertThat(plan.describe()).isEqualTo("No bus trips planned this week.");
    }

    @Test
    void tripsWithNoUsableFareAreAnError() {
        assertThatThrownBy(() -> CheapestTicket.plan(new int[]{1, 0, 0, 0, 0, 0, 0}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CheapestTicket.plan(new int[]{-1, 0, 0, 0, 0, 0, 0}, List.of(SINGLE)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CheapestTicket.plan(new int[6], List.of(SINGLE)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
