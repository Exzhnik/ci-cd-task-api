package com.exzhnik.taskapi.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.exzhnik.taskapi.common.TaskNotFoundException;

class TaskServiceTest {

    private TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService(new TaskRepository());
    }

    @Test
    void createsTaskWithTrimmedTitleAndNewTaskDefaults() {
        Task task = service.create("  Prepare the report  ");

        assertThat(task.id()).isPositive();
        assertThat(task.title()).isEqualTo("Prepare the report");
        assertThat(task.completed()).isFalse();
        assertThat(task.createdAt()).isNotNull();
    }

    @Test
    void returnsTasksInCreationOrder() {
        Task first = service.create("first");
        Task second = service.create("second");

        assertThat(service.findAll())
                .extracting(Task::id)
                .containsExactly(first.id(), second.id());
    }

    @Test
    void marksTaskAsCompletedWithoutChangingOtherFields() {
        Task created = service.create("ship it");

        Task updated = service.setCompleted(created.id(), true);

        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.title()).isEqualTo(created.title());
        assertThat(updated.createdAt()).isEqualTo(created.createdAt());
        assertThat(updated.completed()).isTrue();
        assertThat(service.findById(created.id()).completed()).isTrue();
    }

    @Test
    void deletesExistingTask() {
        Task task = service.create("remove me");

        service.delete(task.id());

        assertThat(service.findAll()).isEmpty();
    }

    @Test
    void reportsMissingTaskOnRead() {
        assertThatThrownBy(() -> service.findById(999))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void reportsMissingTaskOnDelete() {
        assertThatThrownBy(() -> service.delete(999))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void supportsAnEmptyTaskList() {
        List<Task> tasks = service.findAll();

        assertThat(tasks).isEmpty();
    }
}
