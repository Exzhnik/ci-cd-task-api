package com.exzhnik.taskapi.task;

import java.util.List;

import org.springframework.stereotype.Service;

import com.exzhnik.taskapi.common.TaskNotFoundException;

@Service
public class TaskService {

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    public List<Task> findAll() {
        return repository.findAll();
    }

    public Task findById(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    public Task create(String title) {
        return repository.create(title.strip());
    }

    public Task setCompleted(long id, boolean completed) {
        Task task = findById(id);
        return repository.save(task.withCompleted(completed));
    }

    public void delete(long id) {
        if (!repository.deleteById(id)) {
            throw new TaskNotFoundException(id);
        }
    }
}
