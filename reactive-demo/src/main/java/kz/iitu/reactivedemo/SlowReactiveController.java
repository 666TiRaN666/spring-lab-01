package kz.iitu.reactivedemo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.Map;

/** Same delay (variant 7: 300 ms), three implementations. */
@RestController
class SlowReactiveController {
    static final Duration DELAY = Duration.ofMillis(300);

    /** Non-blocking: a timer completes the Mono later; no thread waits in the meantime. */
    @GetMapping("/slow")
    Mono<Map<String, Object>> slow() {
        return Mono.delay(DELAY)
                .map(t -> Map.of("ok", true, "thread", Thread.currentThread().getName()));
    }

    /** The mistake: a blocking call pasted into a reactive app holds an event-loop thread for 300 ms. */
    @GetMapping("/blocking")
    Mono<Map<String, Object>> blocking() throws InterruptedException {
        Thread.sleep(DELAY);
        return Mono.just(Map.of("ok", true, "thread", Thread.currentThread().getName()));
    }

    /** The fix without removing the sleep: move it off the event loop to Reactor's pool for blocking work. */
    @GetMapping("/fixed")
    Mono<Map<String, Object>> fixed() {
        return Mono.fromCallable(() -> {
                    Thread.sleep(DELAY);
                    return Map.<String, Object>of("ok", true, "thread", Thread.currentThread().getName());
                })
                .subscribeOn(Schedulers.boundedElastic());
    }
}
