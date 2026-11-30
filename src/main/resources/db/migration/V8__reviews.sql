-- Lab 13: book reviews (variant 7 caches ReviewService.forBook)
create table reviews (
    id         bigserial    primary key,
    book_id    bigint       not null,        -- book rows are created by Hibernate in dev, so no FK here
    author     varchar(60)  not null,
    rating     smallint     not null check (rating between 1 and 5),
    text       varchar(500) not null,
    status     varchar(20)  not null default 'PENDING',
    created_at timestamp with time zone not null default now()
);
create index idx_reviews_book on reviews (book_id);

insert into reviews (book_id, author, rating, text, status, created_at) values
    (1, 'reader', 5, 'The best book about Java idioms.', 'APPROVED', now() - interval '3 days'),
    (1, 'user',   4, 'Dense, but every item is useful.', 'APPROVED', now() - interval '2 days'),
    (2, 'reader', 3, 'Fun puzzles, a little dated.', 'APPROVED', now() - interval '10 days'),
    (4, 'user',   5, 'Changed how I name things.', 'APPROVED', now() - interval '1 day');
