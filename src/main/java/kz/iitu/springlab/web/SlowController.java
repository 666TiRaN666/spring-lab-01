package kz.iitu.springlab.web;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Lab 13, task 4: an endpoint that does nothing but wait (variant 7: 300 ms), so the measurement isolates the
 * effect of threads. It exists only in the perf profile; the response echoes the thread that served it.
 */
@Profile("perf")
@RestController
public class SlowController {
    static final long DELAY_MS = 300;

    @GetMapping("/api/slow")
    public Map<String, Object> slow() throws InterruptedException {
        Thread.sleep(DELAY_MS);
        return Map.of("ok", true, "thread", Thread.currentThread().toString());
    }
}
