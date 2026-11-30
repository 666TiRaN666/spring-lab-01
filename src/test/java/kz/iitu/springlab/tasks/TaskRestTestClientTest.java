package kz.iitu.springlab.tasks;

import kz.iitu.springlab.federation.TrainingTokenIssuer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Task 7: RestTestClient (Spring Framework 7) against a RUNNING embedded Tomcat on a random port — real HTTP,
 * real filter chain, real JWT validation and the real PostgreSQL test database. Not MockMvc.
 */
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/springlab_test")
@AutoConfigureRestTestClient
@ActiveProfiles("dev")
class TaskRestTestClientTest {
    @Autowired RestTestClient client;
    @Autowired TrainingTokenIssuer issuer;
    @Autowired TaskRepository repository;
    final List<Long> created = new ArrayList<>();

    String bearer() {
        return "Bearer " + issuer.issue(new TrainingTokenIssuer.Request(TrainingTokenIssuer.Preset.VALID,
                "user-1042", List.of("viewer"), "finance", "tasks:read tasks:write"));
    }

    @AfterEach
    void cleanUp() { repository.deleteAllById(created); }   // a real server commits, so clean up explicitly

    @Test
    void createsTaskOverHttp() {
        TaskResponse body = client.post().uri("/api/tasks")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Created over HTTP\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueMatches(HttpHeaders.LOCATION, "/api/tasks/\\d+")
                .expectBody(TaskResponse.class)
                .returnResult().getResponseBody();
        assertNotNull(body);
        created.add(body.id());
        assertEquals("Created over HTTP", body.title());
        assertTrue(repository.findById(body.id()).isPresent());
    }

    @Test
    void readsTaskOverHttp() {
        Task saved = repository.save(new Task("Read over HTTP", Instant.parse("2026-11-30T09:00:00Z")));
        created.add(saved.getId());

        client.get().uri("/api/tasks/{id}", saved.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(saved.getId())
                .jsonPath("$.title").isEqualTo("Read over HTTP")
                .jsonPath("$.completed").isEqualTo(false);

        client.get().uri("/api/tasks/{id}", saved.getId())          // same request without a token
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
