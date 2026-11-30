package kz.iitu.springlab.reviews;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Variant 7: the review moderation check, moved off the request thread with @Async. */
@Service
public class ModerationService {
    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);
    static final Duration CHECK_TIME = Duration.ofSeconds(2);          // stands in for a moderation API
    private static final Set<String> BANNED = Set.of("spam", "scam", "buy now");

    private final ReviewService reviews;

    public ModerationService(ReviewService reviews) { this.reviews = reviews; }

    /** Takes identifiers, not the entity: this runs on another thread, outside the caller's transaction. */
    @Async
    public CompletableFuture<String> check(long bookId, long reviewId, String text) {
        log.info("moderation check for review {} on {}", reviewId, Thread.currentThread().getName());
        sleep();
        String lower = text.toLowerCase(Locale.ROOT);
        String status = BANNED.stream().anyMatch(lower::contains) ? "REJECTED" : "APPROVED";
        reviews.applyModeration(bookId, reviewId, status);
        log.info("moderation of review {} finished: {} on {}", reviewId, status, Thread.currentThread().getName());
        return CompletableFuture.completedFuture(status);
    }

    /** The mistake kept for the defence: a call through 'this' bypasses the proxy, so @Async is ignored. */
    public CompletableFuture<String> checkViaSelfInvocation(long bookId, long reviewId, String text) {
        return this.check(bookId, reviewId, text);
    }

    private static void sleep() {
        try {
            Thread.sleep(CHECK_TIME);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
