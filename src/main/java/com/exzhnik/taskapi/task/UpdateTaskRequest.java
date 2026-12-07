package com.exzhnik.taskapi.task;

import jakarta.validation.constraints.NotNull;

public record UpdateTaskRequest(@NotNull(message = "completed must be provided") Boolean completed) {
}
