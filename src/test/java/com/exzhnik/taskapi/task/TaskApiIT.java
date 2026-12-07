package com.exzhnik.taskapi.task;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class TaskApiIT {

    @Autowired
    private RestTestClient restClient;

    @Test
    void completesFullTaskLifecycleOverHttp() {
        EntityExchangeResult<Task> created = restClient.post()
                .uri("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateTaskRequest("Write the report"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Task.class)
                .returnResult();

        Task task = created.getResponseBody();
        assertThat(task).isNotNull();
        assertThat(task.id()).isPositive();
        assertThat(task.title()).isEqualTo("Write the report");
        assertThat(task.completed()).isFalse();

        restClient.get()
                .uri("/api/tasks")
                .exchange()
                .expectStatus().isOk()
                .expectBody(Task[].class)
                .value(tasks -> assertThat(tasks)
                        .extracting(Task::id)
                        .contains(task.id()));

        restClient.patch()
                .uri("/api/tasks/{id}", task.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateTaskRequest(true))
                .exchange()
                .expectStatus().isOk()
                .expectBody(Task.class)
                .value(updated -> assertThat(updated.completed()).isTrue());

        restClient.delete()
                .uri("/api/tasks/{id}", task.id())
                .exchange()
                .expectStatus().isNoContent();

        restClient.get()
                .uri("/api/tasks/{id}", task.id())
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void rejectsBlankTitleWithProblemDetail() {
        restClient.post()
                .uri("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateTaskRequest("   "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors.title").exists();
    }

    @Test
    void returnsNotFoundForUnknownTask() {
        restClient.get()
                .uri("/api/tasks/999999")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.detail").exists();
    }
}
