package kz.iitu.springlab.reviews;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "reviews")
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private long bookId;

    @Column(nullable = false, length = 60)
    private String author;

    @Column(nullable = false)
    private short rating;

    @Column(nullable = false, length = 500)
    private String text;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Review() { }

    public Review(long bookId, String author, int rating, String text, Instant createdAt) {
        this.bookId = bookId;
        this.author = author;
        this.rating = (short) rating;
        this.text = text;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public long getBookId() { return bookId; }
    public String getAuthor() { return author; }
    public int getRating() { return rating; }
    public String getText() { return text; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setRating(int rating) { this.rating = (short) rating; }
    public void setText(String text) { this.text = text; }
    public void setStatus(String status) { this.status = status; }
}
