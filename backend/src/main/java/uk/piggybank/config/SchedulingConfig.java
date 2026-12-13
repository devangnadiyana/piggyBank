package uk.piggybank.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on the background jobs (@Scheduled methods): pushing alerts, the morning briefing and
 * the web price check.
 *
 * Kept in its own class so one setting, piggybank.jobs.enabled, can switch them all off. The
 * tests do that and run each job by hand, so nothing happens behind a test's back.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "piggybank.jobs.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
