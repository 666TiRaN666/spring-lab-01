package kz.iitu.springlab.reviews;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByBookIdOrderByCreatedAtAsc(long bookId);

    long countByCreatedAtAfter(Instant since);

    @Query("select avg(r.rating) from Review r where r.createdAt > :since")
    Double averageRatingSince(Instant since);
}
