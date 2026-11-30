package kz.iitu.springlab;

import jakarta.persistence.EntityManagerFactory;
import kz.iitu.springlab.reviews.BookReviews;
import kz.iitu.springlab.reviews.ModerationService;
import kz.iitu.springlab.reviews.ReviewDto;
import kz.iitu.springlab.reviews.ReviewService;
import kz.iitu.springlab.reviews.WeeklyDigestJob;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Lab 13, tasks 1–3, variant 7: ReviewService.forBook in Caffeine, @Async moderation, weekly digest cron. */
@Tag("integration")
@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/springlab_test")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class Lab13CacheAsyncScheduleTests {
    @Autowired ReviewService reviews;
    @Autowired ModerationService moderation;
    @Autowired WeeklyDigestJob digest;
    @Autowired CacheManager cacheManager;
    @Autowired EntityManagerFactory emf;
    @Autowired ThreadPoolTaskExecutor applicationTaskExecutor;
    @Autowired ScheduledAnnotationBeanPostProcessor scheduled;
    @Autowired MockMvc mvc;
    Cache cache;
    Statistics stats;

    @BeforeEach
    void setUp() {
        cache = cacheManager.getCache("reviews");
        cache.clear();
        stats = emf.unwrap(SessionFactory.class).getStatistics();
    }

    private long statementsDuring(Runnable action) {
        long before = stats.getPrepareStatementCount();
        action.run();
        return stats.getPrepareStatementCount() - before;
    }

    @Test
    void secondReadIsServedFromTheCacheWithoutSql() {
        assertEquals("CaffeineCache", cache.getClass().getSimpleName());
        BookReviews[] reads = new BookReviews[2];
        long firstSql = statementsDuring(() -> reads[0] = reviews.forBook(1));
        long secondSql = statementsDuring(() -> reads[1] = reviews.forBook(1));

        assertTrue(firstSql >= 1, "the first read queries the database");
        assertEquals(0, secondSql, "the second read must not issue SQL");
        assertSame(reads[0], reads[1]);                       // the very same cached DTO
        assertNotNull(cache.get(1L));
        assertNull(cache.get(2L), "only the book that was read is cached");
    }

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    void everyWritePathEvictsTheBook() throws Exception {
        reviews.forBook(1);
        ReviewDto added = reviews.add(1, "admin", 4, "Added in a test");
        assertNull(cache.get(1L), "add evicts");

        reviews.forBook(1);
        reviews.update(1, added.id(), 5, "Updated in a test");
        assertNull(cache.get(1L), "update evicts");

        BookReviews afterUpdate = reviews.forBook(1);
        assertEquals("Updated in a test", afterUpdate.reviews().getLast().text());
        assertEquals("PENDING", afterUpdate.reviews().getLast().status());
        moderation.check(1, added.id(), "Updated in a test").get(5, TimeUnit.SECONDS);   // async write path
        assertNull(cache.get(1L), "the async moderation evicts too");
        assertEquals("APPROVED", reviews.forBook(1).reviews().getLast().status());

        reviews.delete(1, added.id());
        assertNull(cache.get(1L), "delete evicts");
        assertTrue(reviews.forBook(1).reviews().stream().noneMatch(r -> r.id() == added.id()));
    }

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    void asyncCheckReturnsImmediatelyButSelfInvocationBlocks() throws Exception {
        ReviewDto r1 = reviews.add(2, "admin", 1, "buy now, cheap SPAM");
        long t0 = System.nanoTime();
        var future = moderation.check(2, r1.id(), r1.text());
        long asyncMs = (System.nanoTime() - t0) / 1_000_000;
        assertTrue(asyncMs < 500, "the proxy hands the call to the executor: " + asyncMs + " ms");
        assertEquals("REJECTED", future.get(5, TimeUnit.SECONDS));

        ReviewDto r2 = reviews.add(2, "admin", 5, "Clean review");
        t0 = System.nanoTime();
        moderation.checkViaSelfInvocation(2, r2.id(), r2.text()).get();
        long selfMs = (System.nanoTime() - t0) / 1_000_000;
        assertTrue(selfMs >= 2000, "self-invocation bypasses the proxy and blocks: " + selfMs + " ms");

        reviews.delete(2, r1.id());
        reviews.delete(2, r2.id());
    }

    @Test
    void asyncExecutorIsSizedAndNamed() {
        assertEquals(4, applicationTaskExecutor.getCorePoolSize());
        assertEquals(8, applicationTaskExecutor.getMaxPoolSize());
        assertEquals(50, applicationTaskExecutor.getQueueCapacity());
        assertEquals("async-", applicationTaskExecutor.getThreadNamePrefix());
    }

    @Test
    void weeklyDigestIsACronOnMondayNineInAlmaty() {
        CronTask task = scheduled.getScheduledTasks().stream()
                .map(t -> t.getTask()).filter(CronTask.class::isInstance).map(CronTask.class::cast)
                .filter(t -> t.getExpression().equals("0 0 9 * * MON")).findFirst().orElseThrow();
        assertNotNull(task);
        var next = digest.nextRun();
        assertEquals(DayOfWeek.MONDAY, next.getDayOfWeek());
        assertEquals(9, next.getHour());
        assertEquals(ZoneId.of("Asia/Almaty"), next.getZone());

        digest.weeklyDigest();
        assertTrue(digest.lastDigest().contains("reviews in the last 7 days"), digest.lastDigest());
    }

    @Test
    void reviewEndpointAnswersBeforeModerationFinishesAndUpdateIsForAdmins() throws Exception {
        long t0 = System.nanoTime();
        mvc.perform(post("/api/books/3/reviews").with(user("user").roles("USER")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4,\"text\":\"Endpoint test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.moderation").value("submitted to the async- executor"));
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 1500, "the request does not wait for the 2 s check");

        mvc.perform(put("/api/books/3/reviews/1").with(user("user").roles("USER")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":1,\"text\":\"x\"}"))
                .andExpect(status().isForbidden());
        Thread.sleep(2500);     // let the background check finish before the context is reused
    }
}
