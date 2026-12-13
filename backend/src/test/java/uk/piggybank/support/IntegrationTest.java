package uk.piggybank.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The parent of every test that needs the whole app: a real web server on a random port and a real
 * PostgreSQL database, so these tests exercise exactly what runs in production. The same Flyway
 * migrations build the database, and every request goes through the real security checks.
 *
 * Where the database comes from:
 *   - normally, a throwaway Postgres in Docker, started once for all the tests (Testcontainers);
 *   - if TEST_DATABASE_URL is set, that database instead, for machines without Docker.
 *
 * All these test classes share one running app (Spring caches it), so each test signs up its own
 * people and uses product names nobody else uses. Tests never depend on each other's data.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "classpath:piggybank-test.properties")
public abstract class IntegrationTest {

    private static final PostgreSQLContainer POSTGRES = startPostgresUnlessGiven();

    private static PostgreSQLContainer startPostgresUnlessGiven() {
        if (System.getenv("TEST_DATABASE_URL") != null) {
            return null;
        }
        PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
        // Started once and left running; Testcontainers removes it when the test run ends.
        postgres.start();
        return postgres;
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        if (POSTGRES != null) {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        } else {
            registry.add("spring.datasource.url", () -> System.getenv("TEST_DATABASE_URL"));
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DATABASE_USER", "piggybank"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DATABASE_PASSWORD", "piggybank"));
        }
    }

    @Autowired
    private Environment environment;

    /** A fresh client for the running app, not logged in. */
    protected Api api() {
        return new Api("http://127.0.0.1:" + environment.getProperty("local.server.port"));
    }

    /** A brand-new person, signed up and logged in. */
    protected Api newPerson() {
        return api().signUp();
    }

    /** A product name no other test uses, so tests cannot see each other's prices. */
    protected static String uniqueProduct(String name) {
        return name + " " + java.util.UUID.randomUUID().toString().substring(0, 8);
    }
}
