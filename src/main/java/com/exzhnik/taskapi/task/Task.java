package com.exzhnik.taskapi.task;

import java.time.Instant;

public record Task(long id, String title, boolean completed, Instant createdAt) {

    public Task withCompleted(boolean newCompleted) {
        return new Task(id, title, newCompleted, createdAt);
    }
}
