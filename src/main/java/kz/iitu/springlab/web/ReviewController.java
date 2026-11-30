package kz.iitu.springlab.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import kz.iitu.springlab.reviews.BookReviews;
import kz.iitu.springlab.reviews.ModerationService;
import kz.iitu.springlab.reviews.ReviewDto;
import kz.iitu.springlab.reviews.ReviewService;
import kz.iitu.springlab.reviews.WeeklyDigestJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/** Lab 13 reviews of a book (lab 10 rules: logged-in user, CSRF token for writes; update/delete for ADMIN). */
@RestController
public class ReviewController {
    private static final Logger log = LoggerFactory.getLogger(ReviewController.class);
    private final ReviewService reviews;
    private final ModerationService moderation;
    private final WeeklyDigestJob digest;

    public ReviewController(ReviewService reviews, ModerationService moderation, WeeklyDigestJob digest) {
        this.reviews = reviews;
        this.moderation = moderation;
        this.digest = digest;
    }

    public record ReviewRequest(@Min(1) @Max(5) int rating, @NotBlank @Size(max = 500) String text) { }

    @GetMapping("/api/books/{bookId}/reviews")
    public BookReviews forBook(@PathVariable long bookId) { return reviews.forBook(bookId); }

    /** selfInvoke=true reproduces the self-invocation mistake: the check then runs on the request thread. */
    @PostMapping("/api/books/{bookId}/reviews")
    public ResponseEntity<Map<String, Object>> add(@PathVariable long bookId, @Valid @RequestBody ReviewRequest request,
                                                   @RequestParam(defaultValue = "false") boolean selfInvoke,
                                                   Principal principal) {
        long start = System.nanoTime();
        ReviewDto saved = reviews.add(bookId, principal.getName(), request.rating(), request.text());   // committed here
        log.info("review {} saved on {} — starting moderation ({})", saved.id(), Thread.currentThread().getName(),
                selfInvoke ? "self-invocation" : "@Async proxy");
        if (selfInvoke) moderation.checkViaSelfInvocation(bookId, saved.id(), saved.text());
        else moderation.check(bookId, saved.id(), saved.text());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("review", saved);
        body.put("requestThread", Thread.currentThread().getName());
        body.put("moderation", selfInvoke ? "ran on the request thread (self-invocation)" : "submitted to the async- executor");
        body.put("handledInMs", (System.nanoTime() - start) / 1_000_000);
        return ResponseEntity.created(URI.create("/api/books/" + bookId + "/reviews")).body(body);
    }

    @PutMapping("/api/books/{bookId}/reviews/{reviewId}")
    public ReviewDto update(@PathVariable long bookId, @PathVariable long reviewId, @Valid @RequestBody ReviewRequest request) {
        return reviews.update(bookId, reviewId, request.rating(), request.text());
    }

    @DeleteMapping("/api/books/{bookId}/reviews/{reviewId}")
    public ResponseEntity<Void> delete(@PathVariable long bookId, @PathVariable long reviewId) {
        reviews.delete(bookId, reviewId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/lab13/digest")
    public Map<String, Object> digest() {
        return Map.of("lastDigest", digest.lastDigest(), "nextRun", digest.nextRun().toString());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail notFound(NoSuchElementException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
