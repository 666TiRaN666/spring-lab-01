package kz.iitu.reactivedemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class SlowReactiveControllerTest {
    @Autowired WebTestClient client;

    @Test
    void slowRunsOnReactorTimerThread() {
        client.get().uri("/slow").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.thread").value(t -> org.junit.jupiter.api.Assertions.assertTrue(
                        t.toString().startsWith("parallel-"), "Mono.delay completes on a parallel- thread: " + t));
    }

    @Test
    void blockingRunsOnTheEventLoopAndFixedDoesNot() {
        client.get().uri("/blocking").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.thread").value(t -> org.junit.jupiter.api.Assertions.assertTrue(
                        t.toString().contains("-http-"), "Netty event-loop thread (webflux-http-epoll-N in Boot 4): " + t));
        client.get().uri("/fixed").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.thread").value(t -> org.junit.jupiter.api.Assertions.assertTrue(
                        t.toString().startsWith("boundedElastic-"), "boundedElastic thread: " + t));
    }
}
