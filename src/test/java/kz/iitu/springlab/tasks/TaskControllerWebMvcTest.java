package kz.iitu.springlab.tasks;

import kz.iitu.springlab.federation.AccessAudit;
import kz.iitu.springlab.federation.ResourceServerConfiguration;
import kz.iitu.springlab.federation.TrainingKeys;
import kz.iitu.springlab.web.TaskController;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Task 5: only the MVC layer — TaskController, Jackson, validation, the advice and the real bearer-token rules
 * of the API chain. TaskService is a Mockito mock; there is no database and no HTTP server.
 */
@Tag("slice")
@WebMvcTest(TaskController.class)
@Import({ResourceServerConfiguration.class, TrainingKeys.class, AccessAudit.class})
class TaskControllerWebMvcTest {
    static final Instant CREATED = Instant.parse("2026-11-30T09:00:00Z");

    @Autowired MockMvc mvc;
    @MockitoBean TaskService service;

    static JwtRequestPostProcessor scopes(String... scopes) {
        return jwt().authorities(java.util.Arrays.stream(scopes).map(s -> (org.springframework.security.core.GrantedAuthority) new SimpleGrantedAuthority("SCOPE_" + s)).toList());
    }

    @Test
    void listReturnsPageOfTasks() throws Exception {
        when(service.findAll(0, 20, "createdAt,asc", null)).thenReturn(new TaskPage(
                List.of(new TaskResponse(1L, "Write tests", false, CREATED)), 0, 20, 1, 1, "createdAt,asc"));

        mvc.perform(get("/api/tasks").with(scopes("tasks:read")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].title").value("Write tests"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getByIdReturnsTask() throws Exception {
        when(service.findById(1)).thenReturn(new TaskResponse(1L, "Write tests", true, CREATED));

        mvc.perform(get("/api/tasks/1").with(scopes("tasks:read")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Write tests"))
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.createdAt").value("2026-11-30T09:00:00Z"));
    }

    @Test
    void missingTaskIsMappedTo404() throws Exception {
        when(service.findById(99)).thenThrow(new TaskNotFoundException(99));

        mvc.perform(get("/api/tasks/99").with(scopes("tasks:read")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Task not found"))
                .andExpect(jsonPath("$.taskId").value(99));
    }

    @Test
    void postCreatesTask() throws Exception {
        when(service.create("Prepare slides")).thenReturn(new TaskResponse(5L, "Prepare slides", false, CREATED));

        mvc.perform(post("/api/tasks").with(scopes("tasks:write"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Prepare slides\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.completed").value(false));
        verify(service).create("Prepare slides");
    }

    @Test
    void blankTitleIsRejectedBeforeTheService() throws Exception {
        mvc.perform(post("/api/tasks").with(scopes("tasks:write"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void requestsWithoutTokenOrScopeAreRefused() throws Exception {
        mvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tasks").with(scopes("tasks:read"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isForbidden());
        verify(service, never()).create(any());
    }

    // ---- Task 9 and the additional challenge: PATCH, DELETE and the mapping of service exceptions ----

    @Test
    void patchUpdatesCompletion() throws Exception {
        when(service.updateCompletion(1, true)).thenReturn(new TaskResponse(1L, "Write tests", true, CREATED));

        mvc.perform(patch("/api/tasks/1").with(scopes("tasks:write"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    void patchWithoutCompletedFlagIsRejected() throws Exception {
        mvc.perform(patch("/api/tasks/1").with(scopes("tasks:write"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void deleteReturns204AndMissingTaskReturns404() throws Exception {
        mvc.perform(delete("/api/tasks/2").with(scopes("tasks:write"))).andExpect(status().isNoContent());
        verify(service).delete(2);

        doThrow(new TaskNotFoundException(3)).when(service).delete(3);
        mvc.perform(delete("/api/tasks/3").with(scopes("tasks:write")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Task 3 not found"));
    }

    @Test
    void invalidPageParametersFromTheServiceBecome400() throws Exception {
        when(service.findAll(-1, 20, "createdAt,asc", null))
                .thenThrow(new InvalidPageRequestException("page must be 0 or greater"));

        mvc.perform(get("/api/tasks").param("page", "-1").with(scopes("tasks:read")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.detail").value("page must be 0 or greater"));
    }

    @Test
    void listPassesFilterAndSortToTheService() throws Exception {
        when(service.findAll(1, 2, "title,desc", true)).thenReturn(new TaskPage(List.of(), 1, 2, 0, 0, "title,desc"));

        mvc.perform(get("/api/tasks").param("page", "1").param("size", "2").param("sort", "title,desc")
                        .param("completed", "true").with(scopes("tasks:read")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.sort").value("title,desc"));
    }
}
