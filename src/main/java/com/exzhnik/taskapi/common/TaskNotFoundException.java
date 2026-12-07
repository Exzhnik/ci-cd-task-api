package com.exzhnik.taskapi.common;

public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(long id) {
        super("Task %d was not found".formatted(id));
    }
}
