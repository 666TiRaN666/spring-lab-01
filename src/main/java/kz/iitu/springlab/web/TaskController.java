package kz.iitu.springlab.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kz.iitu.springlab.tasks.InvalidPageRequestException;
import kz.iitu.springlab.tasks.TaskNotFoundException;
import kz.iitu.springlab.tasks.TaskPage;
import kz.iitu.springlab.tasks.TaskResponse;
import kz.iitu.springlab.tasks.TaskService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/** Lab 12 task API. Bearer token with scope tasks:read / tasks:write (ResourceServerConfiguration). */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService service;

    public TaskController(TaskService service) { this.service = service; }

    public record CreateTaskRequest(@NotBlank @Size(max = 120) String title) { }

    public record CompletionRequest(@NotNull Boolean completed) { }

    @GetMapping
    public TaskPage list(@RequestParam(defaultValue = "0") int page,
                         @RequestParam(defaultValue = "20") int size,
                         @RequestParam(defaultValue = "createdAt,asc") String sort,
                         @RequestParam(required = false) Boolean completed) {
        return service.findAll(page, size, sort, completed);
    }

    @GetMapping("/{id}")
    public TaskResponse byId(@PathVariable long id) { return service.findById(id); }

    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request) {
        TaskResponse created = service.create(request.title());
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    @PatchMapping("/{id}")
    public TaskResponse complete(@PathVariable long id, @Valid @RequestBody CompletionRequest request) {
        return service.updateCompletion(id, request.completed());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(TaskNotFoundException.class)
    public ProblemDetail notFound(TaskNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Task not found");
        problem.setProperty("taskId", ex.getId());
        return problem;
    }

    @ExceptionHandler({InvalidPageRequestException.class, IllegalArgumentException.class})
    public ProblemDetail badRequest(RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid request");
        return problem;
    }
}
