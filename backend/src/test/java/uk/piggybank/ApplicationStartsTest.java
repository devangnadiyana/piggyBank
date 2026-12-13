package uk.piggybank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import uk.piggybank.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationStartsTest extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    /**
     * Starting at all proves a lot: every class could be built, Flyway created every table, and
     * Hibernate found that every entity matches its table (ddl-auto=validate).
     */
    @Test
    void theAppStartsOnARealDatabaseBuiltByFlyway() {
        Integer migrations = jdbc.queryForObject("select count(*) from flyway_schema_history where success", Integer.class);
        assertThat(migrations).isGreaterThanOrEqualTo(1);
    }

    @Test
    void theHealthCheckIsPublic() {
        var reply = api().get("/actuator/health");

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.string("status")).isEqualTo("UP");
    }

    @Test
    void everythingElseNeedsALogin() {
        assertThat(api().get("/api/me").status()).isEqualTo(401);
        assertThat(api().getList("/api/watchlist").status()).isEqualTo(401);
        assertThat(api().post("/api/agent/chat", java.util.Map.of("message", "hi")).status()).isEqualTo(401);
    }
}
