package kz.iitu.springlab.tasks;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {
    Page<Task> findByCompleted(boolean completed, Pageable pageable);

    long countByCompleted(boolean completed);

    @Query("select t from Task t where lower(t.title) like lower(concat('%', :text, '%')) order by t.createdAt")
    List<Task> searchByTitle(@Param("text") String text);
}
