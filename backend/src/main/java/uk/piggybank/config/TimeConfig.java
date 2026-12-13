package uk.piggybank.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * The one place the app asks "what time is it?".
 *
 * Classes take a Clock instead of calling Instant.now() themselves, so a test can hand them a
 * clock stopped at any moment: a Monday morning, the last day of a week, three days after an alert.
 * UK time, because "this week" and "7am" mean UK time to the people using the app.
 */
@Configuration
public class TimeConfig {

    public static final ZoneId UK = ZoneId.of("Europe/London");

    @Bean
    public Clock clock() {
        return Clock.system(UK);
    }
}
