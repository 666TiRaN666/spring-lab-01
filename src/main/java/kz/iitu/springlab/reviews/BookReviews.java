package kz.iitu.springlab.reviews;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;

/** The cached value of ReviewService.forBook: the reviews of one book, their average, and when it was loaded. */
public record BookReviews(long bookId, int count, double averageRating, List<ReviewDto> reviews, Instant loadedAt)
        implements Serializable { }
