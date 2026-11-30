# Lab 13 — evidence (Ushuzov Ruslan, IT1-2404IS, variant 7)

Variant 7: delay **300 ms**, Tomcat pool **25** threads for the platform run, concurrency **200** for every measured run.
Machine: 12 logical CPUs (availableProcessors = 12), 15 GB RAM, Linux (Pop!_OS), Java 25, Spring Boot 4.1.1.
Load generator: oha 1.17.0. Every configuration: warm-up `oha -n 500 -c 200` (discarded), then
`oha -n 2000 -c 200 --no-tui --output-format json` (raw JSON kept next to the report). Same command for all rows.

## Computed ceiling before measuring (Little's law, λ = L / W)

* MVC, platform threads: L = 25 threads busy at once, W = 0.3 s → **λ ≤ 25 / 0.3 = 83.3 req/s**.
  The other 175 requests in flight wait in the accept queue, so the expected p50 ≈ 200 / 83.3 ≈ 2.4 s.
* Without a server-side limit the client's concurrency is the limit: 200 / 0.3 = **666.7 req/s**.
* WebFlux blocking on the event loop: 12 event-loop threads (one per CPU) → 12 / 0.3 = **40 req/s**.
* boundedElastic: cap 10 × CPUs = 120 threads → 120 / 0.3 = **400 req/s**.

## Measured

| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |
|---|---|---|---|---|---|
| MVC, platform threads (pool of 25) | 200 | 82.8 | 2711 | 3330 | 0 |
| MVC, virtual threads | 200 | 643.8 | 304 | 362 | 0 |
| WebFlux, Mono.delay | 200 | 648.4 | 303 | 346 | 0 |
| WebFlux, Thread.sleep on the event loop | 200 | 39.8 | 1204 | 49956 | 0 |
| WebFlux, sleep on boundedElastic | 200 | 332.7 | 599 | 1202 | 0 |

Thread field of one response: `http-nio-8080-exec-18` (platform), `VirtualThread[#1957,tomcat-handler-1888]/runnable@ForkJoinPool-1-worker-12`
(virtual), `parallel-5` (Mono.delay), `reactor-http-epoll-11` (blocking on the event loop), `boundedElastic-46` (fixed).

## Explanation

1. With 25 platform threads each held for 300 ms, Little's law caps throughput at 25 / 0.3 = 83.3 req/s; the measured 82.8 req/s is 99.4 % of the ceiling, and the p50 of 2.7 s is the time a request spends queued behind ~175 others (≈ 200 / 83.3 s) plus the 0.3 s of service.
2. Virtual threads remove the pool as the limit: a sleeping virtual thread releases its carrier, so L becomes the client's 200 connections and the ceiling 200 / 0.3 = 666.7 req/s; we measured 643.8 req/s (96.6 %) with p50 = 304 ms, i.e. almost only the delay itself.
3. WebFlux with Mono.delay holds no thread while waiting, so it hits the same client-side ceiling as virtual threads (648.4 req/s, p50 303 ms): both make waiting cheap, by different means.
4. Thread.sleep on the event loop turns Netty's 12 event-loop threads into a pool of 12, so λ = 12 / 0.3 = 40 req/s — measured 39.8 req/s, the most exact prediction of the table.
5. boundedElastic moves the sleep to a pool capped at 10 × 12 = 120 threads, so the best it can do is 120 / 0.3 = 400 req/s; it reached 332.7 req/s (83 %) because 80 of the 200 requests always wait in its queue and every request pays an extra thread hop — it recovers part of the loss, not all, because it is still a bounded pool.

**What surprised me:** for /blocking the p50 was only 1.2 s but p95 = 47.8 s and p99 = 50.0 s — a few requests waited almost the whole 50-second run. Each connection is pinned to one event loop; while that loop sleeps for one connection, the other connections assigned to it are not read at all, and a loop that finishes a request often serves the next request of the same keep-alive connection first. The load is therefore not shared fairly: most requests are fast, a few starve. The average would have hidden this completely, which is why the table reports percentiles.

## Choice for the catalogue

Virtual threads. The catalogue is Spring MVC + Spring Security + Thymeleaf + JPA/JDBC — all blocking APIs. One property gives it the
same waiting throughput as WebFlux without rewriting any code, while WebFlux would need reactive security, a non-blocking database
driver (R2DBC instead of JPA) and new templates, and one blocking call left in a reactive chain collapses it as the /blocking row shows.
With a real database instead of sleep the next limit is the Hikari connection pool (10 connections): λ ≤ 10 / query time.
