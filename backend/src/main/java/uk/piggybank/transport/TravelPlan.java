package uk.piggybank.transport;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.DayOfWeek;
import java.util.UUID;

/** How many bus trips someone makes on each day of a usual week. One row per person. */
@Entity
@Table(name = "travel_plans")
public class TravelPlan {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "trips_monday", nullable = false)
    private int monday;
    @Column(name = "trips_tuesday", nullable = false)
    private int tuesday;
    @Column(name = "trips_wednesday", nullable = false)
    private int wednesday;
    @Column(name = "trips_thursday", nullable = false)
    private int thursday;
    @Column(name = "trips_friday", nullable = false)
    private int friday;
    @Column(name = "trips_saturday", nullable = false)
    private int saturday;
    @Column(name = "trips_sunday", nullable = false)
    private int sunday;

    protected TravelPlan() {
    }

    public TravelPlan(UUID accountId) {
        this.accountId = accountId;
    }

    /** Trips for Monday to Sunday, in that order. */
    public int[] trips() {
        return new int[]{monday, tuesday, wednesday, thursday, friday, saturday, sunday};
    }

    public void setTrips(int[] tripsMondayToSunday) {
        if (tripsMondayToSunday.length != 7) {
            throw new IllegalArgumentException("A week has 7 days");
        }
        monday = tripsMondayToSunday[0];
        tuesday = tripsMondayToSunday[1];
        wednesday = tripsMondayToSunday[2];
        thursday = tripsMondayToSunday[3];
        friday = tripsMondayToSunday[4];
        saturday = tripsMondayToSunday[5];
        sunday = tripsMondayToSunday[6];
    }

    public int tripsOn(DayOfWeek day) {
        return trips()[day.getValue() - 1];
    }

    public UUID getAccountId() {
        return accountId;
    }
}
