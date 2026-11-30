package kz.iitu.springlab.tasks;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class TaskService {
    static final int MAX_PAGE_SIZE = 100;
    static final Set<String> SORTABLE = Set.of("id", "title", "completed", "createdAt");

    private final TaskRepository repository;
    private final Clock clock;

    public TaskService(TaskRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public TaskResponse create(String title) {
        String normalized = title == null ? "" : title.strip();
        if (normalized.isEmpty()) throw new IllegalArgumentException("Title must not be blank");
        return TaskResponse.of(repository.save(new Task(normalized, clock.instant())));
    }

    public TaskResponse findById(long id) {
        return repository.findById(id).map(TaskResponse::of).orElseThrow(() -> new TaskNotFoundException(id));
    }

    /** Additional challenge: page boundaries, sorting, optional filter by completion. */
    public TaskPage findAll(int page, int size, String sort, Boolean completed) {
        if (page < 0) throw new InvalidPageRequestException("page must be 0 or greater");
        if (size < 1 || size > MAX_PAGE_SIZE) throw new InvalidPageRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        String[] parts = sort.split(",");
        String property = parts[0].strip();
        if (!SORTABLE.contains(property)) throw new InvalidPageRequestException("cannot sort by " + property + ", allowed: " + SORTABLE);
        Sort.Direction direction = parts.length > 1 && parts[1].strip().equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        PageRequest request = PageRequest.of(page, size, Sort.by(direction, property).and(Sort.by("id")));
        Page<Task> result = completed == null ? repository.findAll(request) : repository.findByCompleted(completed, request);
        return new TaskPage(result.map(TaskResponse::of).getContent(), page, size,
                result.getTotalElements(), result.getTotalPages(), property + "," + direction.name().toLowerCase());
    }

    @Transactional
    public TaskResponse updateCompletion(long id, boolean completed) {
        Task task = repository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
        if (task.isCompleted() == completed) return TaskResponse.of(task);   // nothing to change, no write
        task.setCompleted(completed);
        return TaskResponse.of(repository.save(task));
    }

    @Transactional
    public void delete(long id) {
        if (!repository.existsById(id)) throw new TaskNotFoundException(id);
        repository.deleteById(id);
    }
}
