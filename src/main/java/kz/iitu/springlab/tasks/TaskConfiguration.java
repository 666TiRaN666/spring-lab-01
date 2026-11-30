package kz.iitu.springlab.tasks;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** The service takes the time from a Clock, so unit tests can fix it. */
@Configuration
public class TaskConfiguration {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
