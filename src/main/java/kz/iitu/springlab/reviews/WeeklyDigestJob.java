package kz.iitu.springlab.reviews;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Variant 7: weekly digest, cron Monday 09:00 with an explicit zone — a cron fires at wall-clock times, so
 * without a zone it would follow whatever zone the server happens to run in.
 */
@Component
public class WeeklyDigestJob {
    private static final Logger log = LoggerFactory.getLogger(WeeklyDigestJob.class);
    private final ReviewRepository reviews;
    private final Clock clock;
    private final String cron;
    private final ZoneId zone;
    private volatile String lastDigest = "not run yet";

    public WeeklyDigestJob(ReviewRepository reviews, Clock clock,
                           @Value("${lab13.digest.cron}") String cron, @Value("${lab13.digest.zone}") String zone) {
        this.reviews = reviews;
        this.clock = clock;
        this.cron = cron;
        this.zone = ZoneId.of(zone);
    }

    @Scheduled(cron = "${lab13.digest.cron}", zone = "${lab13.digest.zone}")
    public void weeklyDigest() {
        var since = clock.instant().minus(Duration.ofDays(7));
        long count = reviews.countByCreatedAtAfter(since);
        Double avg = reviews.averageRatingSince(since);
        lastDigest = String.format("%d reviews in the last 7 days, average rating %.2f", count, avg == null ? 0 : avg);
        log.info("WEEKLY DIGEST {} (thread {})", lastDigest, Thread.currentThread().getName());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void announceNextRun() {
        log.info("WEEKLY DIGEST cron '{}' zone {} — next run {}", cron, zone, nextRun());
    }

    public ZonedDateTime nextRun() {
        return CronExpression.parse(cron).next(ZonedDateTime.now(clock).withZoneSameInstant(zone));
    }

    public String lastDigest() { return lastDigest; }
}
