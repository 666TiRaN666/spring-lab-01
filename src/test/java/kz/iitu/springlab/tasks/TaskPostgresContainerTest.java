package kz.iitu.springlab.tasks;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Task 8: the whole application context against a disposable PostgreSQL 16 started by Testcontainers.
 * @ServiceConnection replaces spring.datasource.*, so the local PostgreSQL on 5432 is not used at all.
 * Without Docker the class is skipped (reported as skipped), it never silently falls back to the local database.
 */
@Tag("integration")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("dev")
class TaskPostgresContainerTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired TaskService service;
    @Autowired TaskRepository repository;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;

    @Test
    void writesAndReadsTaskInContainerDatabase() throws Exception {
        String url = dataSource.getConnection().getMetaData().getURL();
        assertEquals(postgres.getJdbcUrl(), url);
        assertFalse(url.contains(":5432/"), "must not be the developer's PostgreSQL: " + url);
        assertTrue(jdbc.queryForObject("select version()", String.class).startsWith("PostgreSQL 16"));
        assertEquals(7, jdbc.queryForObject("select max(version::int) from flyway_schema_history", Integer.class));

        TaskResponse created = service.create("Stored in a container");
        TaskResponse read = service.findById(created.id());

        assertEquals("Stored in a container", read.title());
        assertEquals(1, repository.count());
        System.out.println("LAB12_CONTAINER url=" + url + " version="
                + jdbc.queryForObject("select version()", String.class));
    }
}
