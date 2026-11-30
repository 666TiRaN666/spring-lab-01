package kz.iitu.springlab.tasks;

import java.time.Instant;

public record TaskResponse(Long id, String title, boolean completed, Instant createdAt) {
    static TaskResponse of(Task task) {
        return new TaskResponse(task.getId(), task.getTitle(), task.isCompleted(), task.getCreatedAt());
    }
}
