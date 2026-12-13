package uk.piggybank;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Where the app starts. SpringApplication.run finds every class marked @Component, @Service,
 * @RestController or @Configuration in this package and below, builds them, wires them together
 * and starts the web server.
 *
 * @ConfigurationPropertiesScan also finds the settings records marked @ConfigurationProperties.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PiggyBankApplication {

    public static void main(String[] args) {
        SpringApplication.run(PiggyBankApplication.class, args);
    }
}
