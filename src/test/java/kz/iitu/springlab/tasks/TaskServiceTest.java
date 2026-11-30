package kz.iitu.springlab.tasks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Tasks 3 and 4: plain JUnit 5 + Mockito, no Spring context, no database. */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {
    static final Instant NOW = Instant.parse("2026-11-30T09:00:00Z");

    @Mock TaskRepository repository;
    TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    static Task stored(long id, String title, boolean completed) {
        Task task = new Task(title, NOW);
        task.setCompleted(completed);
        org.springframework.test.util.ReflectionTestUtils.setField(task, "id", id);
        return task;
    }

    @Test
    @DisplayName("create() saves a new open task with the trimmed title and the current time")
    void createSavesTask() {
        when(repository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(t, "id", 1L);
            return t;
        });

        TaskResponse created = service.create("  Write tests  ");

        ArgumentCaptor<Task> saved = ArgumentCaptor.forClass(Task.class);
        verify(repository).save(saved.capture());
        assertAll(
                () -> assertNotNull(created.id()),
                () -> assertEquals("Write tests", created.title()),
                () -> assertFalse(created.completed()),
                () -> assertEquals(NOW, created.createdAt()),
                () -> assertEquals("Write tests", saved.getValue().getTitle()));
    }

    @Test
    @DisplayName("findById() returns an existing task and asks the repository once")
    void findExistingTask() {
        when(repository.findById(7L)).thenReturn(Optional.of(stored(7, "Read the lecture", false)));

        TaskResponse found = service.findById(7);

        assertEquals("Read the lecture", found.title());
        verify(repository).findById(7L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("findById() turns Optional.empty() into a clear TaskNotFoundException")
    void findMissingTask() {
        when(repository.findById(404L)).thenReturn(Optional.empty());

        TaskNotFoundException ex = assertThrows(TaskNotFoundException.class, () -> service.findById(404));

        assertEquals("Task 404 not found", ex.getMessage());
        assertEquals(404L, ex.getId());
    }

    @Test
    @DisplayName("updateCompletion() marks an open task as completed and saves it")
    void completeTask() {
        Task task = stored(3, "Submit report", false);
        when(repository.findById(3L)).thenReturn(Optional.of(task));
        when(repository.save(task)).thenReturn(task);

        TaskResponse updated = service.updateCompletion(3, true);

        assertTrue(updated.completed());
        verify(repository).save(task);
    }

    // ---- Task 9: tests added for branches that JaCoCo reported as missed ----

    @ParameterizedTest(name = "title [{0}] is rejected without touching the repository")
    @NullSource
    @ValueSource(strings = {"", "   ", "\t\n"})
    void blankTitleIsRejected(String title) {
        assertThrows(IllegalArgumentException.class, () -> service.create(title));
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("updateCompletion() with the current state changes nothing and does not save")
    void sameCompletionStateIsNoOp() {
        when(repository.findById(3L)).thenReturn(Optional.of(stored(3, "Already done", true)));

        TaskResponse result = service.updateCompletion(3, true);

        assertTrue(result.completed());
        verify(repository, never()).save(any());
    }

    @Test
    void updateCompletionOfMissingTaskThrows() {
        when(repository.findById(8L)).thenReturn(Optional.empty());
        assertThrows(TaskNotFoundException.class, () -> service.updateCompletion(8, true));
        verify(repository, never()).save(any());
    }

    @Test
    void deleteRemovesExistingTask() {
        when(repository.existsById(4L)).thenReturn(true);
        service.delete(4);
        verify(repository).deleteById(4L);
    }

    @Test
    void deleteOfMissingTaskThrowsAndDeletesNothing() {
        when(repository.existsById(5L)).thenReturn(false);
        assertThrows(TaskNotFoundException.class, () -> service.delete(5));
        verify(repository, never()).deleteById(any());
    }
}
