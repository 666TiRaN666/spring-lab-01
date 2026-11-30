# Laboratory work 12 — Testing Spring applications

Ushuzov Ruslan, IT1-2404IS. Branch lab12 starts at lab11 (c66f913), preserving labs 1–11.
The handout's `testing-spring-lab` task API is implemented inside this project (package
`kz.iitu.springlab.tasks`, controller `web/TaskController`, Flyway `V7__tasks.sql`).

## The application

`/api/tasks` — Bearer token from the lab 11 chain, scope `tasks:read` (GET) / `tasks:write` (POST, PATCH, DELETE).

| Request | Result |
|---|---|
| `GET /api/tasks?page=0&size=20&sort=createdAt,asc&completed=true` | 200, one page (additional challenge) |
| `GET /api/tasks/{id}` | 200, or 404 problem detail |
| `POST /api/tasks {"title":"…"}` | 201 + `Location`, or 400 for a blank title |
| `PATCH /api/tasks/{id} {"completed":true}` | 200, or 404 |
| `DELETE /api/tasks/{id}` | 204, or 404 |
| invalid `page` / `size` / `sort` | 400 problem detail |

## The tests (testing pyramid)

| Level | Tag | Classes | What starts |
|---|---|---|---|
| Unit | `unit` | `TaskServiceTest` (JUnit 5 + Mockito) | nothing — plain objects, mocked repository, fixed `Clock` |
| Slice | `slice` | `TaskControllerWebMvcTest` (`@WebMvcTest` + MockMvc + `@MockitoBean`), `TaskRepositoryDataJpaTest` and `TaskPaginationTest` (`@DataJpaTest`) | only the MVC layer, or only JPA + Flyway |
| Integration | `integration` | `TaskRestTestClientTest` (RestTestClient, running Tomcat), `TaskPostgresContainerTest` (Testcontainers PostgreSQL 16) | the whole application |

The local PostgreSQL from `.lab08-tools/linux` must be running for the slice and RestTestClient tests
(`./run.sh db`). The Testcontainers test needs Docker and is skipped — reported as skipped — without it.

~~~bash
cd /mnt/games/SpringFramework/spring-lab-01 && ./run.sh db
./mvnw test -Dgroups=unit           # 12 tests, no Spring, no database
./mvnw test -Dgroups=slice          # 20 tests
./mvnw test -Dgroups=integration    # RestTestClient + Testcontainers
./mvnw clean test                   # everything (73 tests) + JaCoCo report
xdg-open target/site/jacoco/index.html
~~~

`mvn jacoco:report` is bound to the `test` phase, so `clean test` already writes `target/site/jacoco/`.

## Coverage (JaCoCo 0.8.16)

| Class | Lines before → after | Branches before → after |
|---|---|---|
| TaskService | 13/26 (50 %) → 26/26 (100 %) | 3/22 (13.6 %) → 22/22 (100 %) |
| TaskController | 9/15 (60 %) → 15/15 (100 %) | no branches |

Added for the missed branches: blank/null title, completing an already completed task (no save),
updating and deleting a missing task, page/size/sort validation, descending sort, the completion filter,
PATCH and DELETE in the controller, and the mapping of service exceptions to 400/404.
