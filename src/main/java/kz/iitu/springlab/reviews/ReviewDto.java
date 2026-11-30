package kz.iitu.springlab.reviews;

import java.io.Serializable;
import java.time.Instant;

/** What the API returns and what the cache stores — never the JPA entity. Serializable keeps a Redis switch cheap. */
public record ReviewDto(long id, long bookId, String author, int rating, String text, String status, Instant createdAt)
        implements Serializable {
    static ReviewDto of(Review r) {
        return new ReviewDto(r.getId(), r.getBookId(), r.getAuthor(), r.getRating(), r.getText(), r.getStatus(), r.getCreatedAt());
    }
}
