package kz.iitu.springlab.reviews;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;

/** Variant 7: forBook is cached per book; every write path — including the async moderation — evicts that book. */
@Service
@CacheConfig(cacheNames = "reviews")
@Transactional(readOnly = true)
public class ReviewService {
    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    private final ReviewRepository reviews;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, Clock clock) {
        this.reviews = reviews;
        this.clock = clock;
    }

    @Cacheable(key = "#bookId", unless = "#result == null")
    public BookReviews forBook(long bookId) {
        log.info("CACHE MISS reviews::{} — loading from the database", bookId);
        List<ReviewDto> list = reviews.findByBookIdOrderByCreatedAtAsc(bookId).stream().map(ReviewDto::of).toList();
        double avg = list.stream().mapToInt(ReviewDto::rating).average().orElse(0);
        return new BookReviews(bookId, list.size(), Math.round(avg * 100) / 100.0, list, clock.instant());
    }

    @Transactional
    @CacheEvict(key = "#bookId")
    public ReviewDto add(long bookId, String author, int rating, String text) {
        return ReviewDto.of(reviews.save(new Review(bookId, author, rating, text, clock.instant())));
    }

    @Transactional
    @CacheEvict(key = "#bookId")
    @PreAuthorize("hasRole('ADMIN')")
    public ReviewDto update(long bookId, long reviewId, int rating, String text) {
        Review review = require(bookId, reviewId);
        review.setRating(rating);
        review.setText(text);
        return ReviewDto.of(review);
    }

    @Transactional
    @CacheEvict(key = "#bookId")
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(long bookId, long reviewId) {
        reviews.delete(require(bookId, reviewId));
    }

    /** Called by ModerationService on an async- thread: a write path too, so it evicts as well. */
    @Transactional
    @CacheEvict(key = "#bookId")
    public void applyModeration(long bookId, long reviewId, String status) {
        require(bookId, reviewId).setStatus(status);
    }

    private Review require(long bookId, long reviewId) {
        return reviews.findById(reviewId).filter(r -> r.getBookId() == bookId)
                .orElseThrow(() -> new NoSuchElementException("review " + reviewId + " of book " + bookId));
    }
}
