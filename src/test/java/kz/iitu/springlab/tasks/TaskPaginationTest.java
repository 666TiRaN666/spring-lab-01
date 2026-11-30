package kz.iitu.springlab.tasks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Additional challenge: pagination and sorting against the real database (JPA slice + TaskService).
 * Each test starts from an empty table inside its own transaction, which is rolled back afterwards.
 */
@Tag("slice")
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/springlab_test",
        "spring.jpa.hibernate.ddl-auto=none"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TaskService.class, TaskConfiguration.class})
class TaskPaginationTest {
    @Autowired TaskRepository repository;
    @Autowired TaskService service;

    @BeforeEach
    void fiveTasks() {
        repository.deleteAll();
        String[] titles = {"Echo", "Alpha", "Delta", "Charlie", "Bravo"};
        for (int i = 0; i < titles.length; i++) {
            Task t = new Task(titles[i], Instant.parse("2026-11-30T09:00:00Z").plusSeconds(i));
            t.setCompleted(i % 2 == 0);                 // Echo, Delta, Bravo completed
            repository.save(t);
        }
    }

    @Test
    void pageBoundaries() {
        TaskPage first = service.findAll(0, 2, "createdAt,asc", null);
        TaskPage last = service.findAll(2, 2, "createdAt,asc", null);
        TaskPage beyond = service.findAll(3, 2, "createdAt,asc", null);

        assertEquals(List.of("Echo", "Alpha"), titles(first));
        assertEquals(5, first.totalElements());
        assertEquals(3, first.totalPages());
        assertEquals(List.of("Bravo"), titles(last));      // the last page is partial
        assertTrue(beyond.content().isEmpty());             // past the end: empty, not an error
    }

    @Test
    void sortingOrder() {
        assertEquals(List.of("Alpha", "Bravo", "Charlie", "Delta", "Echo"), titles(service.findAll(0, 10, "title", null)));
        assertEquals(List.of("Echo", "Delta", "Charlie", "Bravo", "Alpha"), titles(service.findAll(0, 10, "title,DESC", null)));
    }

    @Test
    void filterByCompletionAndEmptyResult() {
        assertEquals(List.of("Bravo", "Delta", "Echo"), titles(service.findAll(0, 10, "title,asc", true)));
        repository.deleteAll();
        TaskPage empty = service.findAll(0, 10, "title,asc", false);
        assertEquals(0, empty.totalElements());
        assertEquals(0, empty.totalPages());
    }

    @ParameterizedTest(name = "page={0}, size={1}, sort={2} -> {3}")
    @CsvSource({
            "-1, 10, title, page must be 0 or greater",
            "0, 0, title, size must be between 1 and 100",
            "0, 101, title, size must be between 1 and 100",
            "0, 10, password, cannot sort by password"})
    void invalidPageParameters(int page, int size, String sort, String message) {
        InvalidPageRequestException ex = assertThrows(InvalidPageRequestException.class,
                () -> service.findAll(page, size, sort, null));
        assertTrue(ex.getMessage().startsWith(message), ex.getMessage());
    }

    private static List<String> titles(TaskPage page) {
        return page.content().stream().map(TaskResponse::title).toList();
    }
}
