package com.exzhnik.taskapi.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TaskApiIT {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void completesFullTaskLifecycleOverHttp() {
        ResponseEntity<Task> created = restTemplate.postForEntity(
                url("/api/tasks"),
                new CreateTaskRequest("Write the report"),
                Task.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        Task task = created.getBody();
        assertThat(task.id()).isPositive();
        assertThat(task.title()).isEqualTo("Write the report");
        assertThat(task.completed()).isFalse();

        ResponseEntity<Task[]> list = restTemplate.getForEntity(url("/api/tasks"), Task[].class);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(list.getBody()).extracting(Task::id).contains(task.id());

        ResponseEntity<Task> completed = restTemplate.exchange(
                url("/api/tasks/" + task.id()),
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateTaskRequest(true)),
                Task.class);

        assertThat(completed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(completed.getBody()).isNotNull();
        assertThat(completed.getBody().completed()).isTrue();

        restTemplate.delete(url("/api/tasks/" + task.id()));

        ResponseEntity<String> afterDelete = restTemplate.getForEntity(
                url("/api/tasks/" + task.id()),
                String.class);
        assertThat(afterDelete.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsBlankTitleWithProblemDetail() {
        ResponseEntity<String> response = restTemplate.postForEntity(
                url("/api/tasks"),
                new CreateTaskRequest("   "),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("title");
    }

    @Test
    void returnsNotFoundForUnknownTask() {
        ResponseEntity<String> response = restTemplate.getForEntity(url("/api/tasks/999999"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("999999");
    }

    private URI url(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
