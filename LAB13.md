# Laboratory work 13 — caching, @Async, @Scheduled, virtual threads vs WebFlux

Ushuzov Ruslan, IT1-2404IS. Journal 18, variant 18 % 12 + 1 = **7**:
`ReviewService.forBook` · Caffeine | review moderation check (@Async) | weekly digest, cron Mon 09:00 | 300 ms · 25 · 200.

Branch lab13 starts at lab12 (a1daa36). The reactive project is `reactive-demo/` (Spring Reactive Web only, port 8081).
Measurements and their explanation: [docs/lab13-evidence.md](docs/lab13-evidence.md).

## What was added

| Part | Files |
|---|---|
| Cache (task 1) | `spring-boot-starter-cache`, `caffeine`; `reviews/CacheConfiguration` (`@EnableCaching`); `ReviewService` — `@Cacheable(key="#bookId")` on `forBook`, `@CacheEvict` on add, update, delete **and** the async `applyModeration`; the cached value is the `BookReviews` record, never the entity; `spring.cache.caffeine.spec: maximumSize=500,expireAfterWrite=10m,recordStats` |
| Data | Flyway `V8__reviews.sql`, `Review`, `ReviewRepository`, `ReviewController` (`/api/books/{id}/reviews`) |
| @Async (task 2) | `AsyncConfiguration` (`@EnableAsync`), `ModerationService.check(bookId, reviewId, text)` — identifiers, not the entity; executor `async-`, core 4, max 8, queue 50; `?selfInvoke=true` reproduces the self-invocation mistake |
| @Scheduled (task 3) | `@EnableScheduling`, `WeeklyDigestJob` — `cron "0 0 9 * * MON"`, `zone Asia/Almaty`, thread prefix `sched-`; `GET /api/lab13/digest` |
| Virtual threads (task 4) | `SlowController` (`/api/slow`, 300 ms) and `PerfSecurityConfiguration` exist **only in the perf profile**; `application-perf.yml` (port 8080, Tomcat max 25 threads), `application-vt.yml` (`spring.threads.virtual.enabled`) |
| WebFlux (task 5) | `reactive-demo/` — `/slow` (Mono.delay), `/blocking` (sleep on the event loop), `/fixed` (boundedElastic) |
| Actuator | exposure `caches, metrics, scheduledtasks` (ADMIN, lab 10) |
| Tests | `Lab13CacheAsyncScheduleTests` (6), `reactive-demo/…/SlowReactiveControllerTest` (2); all 79 + 2 tests pass |

## Run

~~~bash
cd /mnt/games/SpringFramework/spring-lab-01 && ./run.sh                     # tasks 1–3, port 8081, SQL in the log
~~~

Cache, async and schedule — second terminal (log in as admin once):

~~~bash
source /mnt/games/Opencode/SpringFramework/Lab13/defence13.sh
get 1; get 1                     # first read: SQL + CACHE MISS; second: no SQL
update 1 1; get 1                # update evicts reviews::1, the next read queries again
caches                           # /actuator/caches and hit/miss metrics
review 4                         # @Async: ~15 ms, log shows http-nio-… and async-1
review 4 self                    # self-invocation: ~2 s, the check runs on the request thread
digest                           # next run Monday 09:00 Asia/Almaty
~~~

Load tests (variant 7: 300 ms, pool 25, concurrency 200), the same command for every configuration:

~~~bash
cd /mnt/games/SpringFramework/spring-lab-01 && ./mvnw -q -DskipTests package && ./run.sh db
java -jar target/spring-lab-01-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev,perf       # platform threads, :8080
java -jar target/spring-lab-01-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev,perf,vt    # virtual threads, :8080
.lab08-tools/linux/bin/oha -n 500  -c 200 http://localhost:8080/api/slow     # warm-up, discard
.lab08-tools/linux/bin/oha -n 2000 -c 200 http://localhost:8080/api/slow     # measure

./mvnw -q -f reactive-demo/pom.xml -DskipTests package
java -jar reactive-demo/target/reactive-demo-0.0.1-SNAPSHOT.jar                           # Reactor Netty, :8081
.lab08-tools/linux/bin/oha -n 2000 -c 200 http://localhost:8081/slow        # also /blocking and /fixed
~~~

Demo of the scheduler at a short interval (does not change the committed cron):

~~~bash
java -jar target/spring-lab-01-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev "--lab13.digest.cron=*/15 * * * * *"
~~~
