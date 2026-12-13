package uk.piggybank.transport;

import org.junit.jupiter.api.Test;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TransportApiTest extends IntegrationTest {

    private static Map<String, Object> fare(String name, String kind, String price) {
        return Map.of("operator", "Go North East", "name", name, "kind", kind, "price", price);
    }

    private static Map<String, Object> week(int... trips) {
        String[] days = {"monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"};
        Map<String, Object> plan = new HashMap<>();
        for (int i = 0; i < 7; i++) {
            plan.put(days[i], trips[i]);
        }
        return plan;
    }

    @Test
    void faresAndAUsualWeekGiveTheCheapestWayToPay() {
        Api commuter = newPerson();
        commuter.post("/api/transport/fares", fare("Single", "SINGLE", "2.00"));
        commuter.post("/api/transport/fares", fare("Return", "RETURN", "3.50"));
        commuter.post("/api/transport/fares", fare("Day", "DAY", "4.50"));
        commuter.post("/api/transport/fares", fare("Week", "WEEK", "18.00"));
        assertThat(commuter.put("/api/transport/plan", week(2, 2, 2, 2, 2, 0, 0)).get("monday")).isEqualTo(2);

        Api.Reply cheapest = commuter.get("/api/transport/cheapest");

        assertThat(cheapest.status()).isEqualTo(200);
        assertThat(cheapest.get("trips")).isEqualTo(10);
        assertThat(cheapest.string("total")).isEqualTo("17.50");
        assertThat(cheapest.get("weekTicket")).isNull();
        assertThat(cheapest.string("savingAgainstSingles")).isEqualTo("2.50");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> days = (List<Map<String, Object>>) cheapest.get("days");
        assertThat(days).hasSize(5).first().satisfies(day -> {
            assertThat(day.get("day")).isEqualTo("MONDAY");
            assertThat(day.get("tickets")).isEqualTo("1 return");
        });
        assertThat(cheapest.string("summary")).contains("£2.50 less than paying singles");
    }

    @Test
    void tripsWithNoFaresCannotBeWorkedOut() {
        Api commuter = newPerson();
        commuter.put("/api/transport/plan", week(1, 0, 0, 0, 0, 0, 0));

        assertThat(commuter.get("/api/transport/cheapest").status()).isEqualTo(422);
    }

    @Test
    void aWeekWithNoPlanCostsNothing() {
        Api.Reply cheapest = newPerson().get("/api/transport/cheapest");

        assertThat(cheapest.status()).isEqualTo(200);
        assertThat(cheapest.string("total")).isEqualTo("0.00");
    }

    @Test
    void impossiblePlansAndFaresAreRefused() {
        Api commuter = newPerson();

        assertThat(commuter.put("/api/transport/plan", week(25, 0, 0, 0, 0, 0, 0)).status()).isEqualTo(400);
        assertThat(commuter.post("/api/transport/fares", fare("Single", "SINGLE", "-2.00")).status()).isEqualTo(400);
        assertThat(commuter.post("/api/transport/fares", fare("Single", "MONTH", "2.00")).status()).isEqualTo(400);
    }

    @Test
    void faresBelongToTheirOwner() {
        Api owner = newPerson();
        String id = owner.post("/api/transport/fares", fare("Single", "SINGLE", "2.00")).string("id");

        assertThat(newPerson().getList("/api/transport/fares").list()).isEmpty();
        assertThat(newPerson().delete("/api/transport/fares/" + id).status()).isEqualTo(404);
        assertThat(owner.delete("/api/transport/fares/" + id).status()).isEqualTo(204);
    }
}
