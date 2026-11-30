package kz.iitu.springlab.reviews;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @Async runs on Spring Boot's applicationTaskExecutor (spring.task.execution: async-, core 4, max 8, queue 50);
 * @Scheduled runs on the task scheduler (spring.task.scheduling: sched-).
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfiguration { }
