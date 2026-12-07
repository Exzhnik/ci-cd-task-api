package com.exzhnik.taskapi.task;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Repository;

@Repository
public class TaskRepository {

    private final ConcurrentMap<Long, Task> tasks = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public Task create(String title) {
        long id = sequence.incrementAndGet();
        Task task = new Task(id, title, false, Instant.now());
        tasks.put(id, task);
        return task;
    }

    public Optional<Task> findById(long id) {
        return Optional.ofNullable(tasks.get(id));
    }

    public List<Task> findAll() {
        return tasks.values().stream()
                .sorted(Comparator.comparingLong(Task::id))
                .toList();
    }

    public Task save(Task task) {
        tasks.put(task.id(), task);
        return task;
    }

    public boolean deleteById(long id) {
        return tasks.remove(id) != null;
    }
}
