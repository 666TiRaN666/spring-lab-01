package kz.iitu.springlab.tasks;

import java.util.List;

/** A stable JSON shape for one page of tasks (instead of serialising Spring Data's Page). */
public record TaskPage(List<TaskResponse> content, int page, int size, long totalElements, int totalPages, String sort) { }
