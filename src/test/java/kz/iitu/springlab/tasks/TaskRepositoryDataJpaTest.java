package kz.iitu.springlab.tasks;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Task 6: a slice — only JPA (entity manager, repositories, Flyway, data source), no web layer and no services.
 * The project's migrations are PostgreSQL SQL, so the slice uses the PostgreSQL test database instead of an
 * embedded H2 (replace = NONE); every test runs in a transaction that is rolled back.
 */
@Tag("slice")
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/springlab_test",
        "spring.jpa.hibernate.ddl-auto=none"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TaskRepositoryDataJpaTest {
    @Autowired TaskRepository repository;
    @Autowired TestEntityManager em;

    @Test
    void savesTwoTasksAndReadsThemBack() {
        Task first = repository.save(new Task("Slice test one", Instant.parse("2026-11-30T09:00:00Z")));
        Task second = new Task("Slice test two", Instant.parse("2026-11-30T09:05:00Z"));
        second.setCompleted(true);
        repository.save(second);
        em.flush();
        em.clear();                                   // force real SELECTs, not the first-level cache

        List<Task> found = repository.findAllById(List.of(first.getId(), second.getId()));

        assertEquals(2, found.size());
        Task reloaded = repository.findById(second.getId()).orElseThrow();
        assertEquals("Slice test two", reloaded.getTitle());
        assertTrue(reloaded.isCompleted());
        assertFalse(repository.findById(first.getId()).orElseThrow().isCompleted());
    }

    @Test
    void customQueriesFilterByTitleAndCompletion() {
        repository.save(new Task("Zebra-marker alpha", Instant.parse("2026-11-30T08:00:00Z")));
        Task done = new Task("zebra-MARKER beta", Instant.parse("2026-11-30T08:01:00Z"));
        done.setCompleted(true);
        repository.save(done);
        em.flush();

        List<Task> byTitle = repository.searchByTitle("ZEBRA-marker");
        assertEquals(List.of("Zebra-marker alpha", "zebra-MARKER beta"), byTitle.stream().map(Task::getTitle).toList());
        assertTrue(repository.findByCompleted(true, PageRequest.of(0, 50)).getContent().contains(done));
        assertTrue(repository.countByCompleted(true) >= 1);
    }
}
