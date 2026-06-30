package com.devboard.task.service;

import com.devboard.task.client.UserServiceClient;
import com.devboard.task.dto.CreateTaskRequest;
import com.devboard.task.dto.TaskResponse;
import com.devboard.task.dto.UpdateTaskRequest;
import com.devboard.task.dto.UserResponse;
import com.devboard.task.entity.Task;
import com.devboard.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserServiceClient userServiceClient;

    public Page<TaskResponse> getAllTasks(Pageable pageable) {
        return taskRepository.findAll(pageable).map(this::toResponse);
    }

    public Page<TaskResponse> getMyTasks(String username, Pageable pageable) {
        return taskRepository.findByCreatedBy(username, pageable).map(this::toResponse);
    }

    public TaskResponse getTaskById(Long id) {
        Task task = findTaskOrThrow(id);
        return toResponseWithUserDetails(task, null);
    }

    public TaskResponse createTask(CreateTaskRequest request, String createdBy, String authToken) {
        // Validate assignee exists in user-service (synchronous HTTP call with circuit breaker)
        if (request.getAssigneeId() != null) {
            boolean exists = userServiceClient.userExists(request.getAssigneeId(), authToken);
            if (!exists) {
                throw new IllegalArgumentException("Assignee user not found: " + request.getAssigneeId());
            }
            log.info("Assignee {} verified via user-service", request.getAssigneeId());
        }

        Task task = Task.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .status(request.getStatus())
                .priority(request.getPriority())
                .assigneeId(request.getAssigneeId())
                .createdBy(createdBy)
                .build();

        Task saved = taskRepository.save(task);
        log.info("Task created: id={}, title='{}', by={}", saved.getId(), saved.getTitle(), createdBy);
        return toResponseWithUserDetails(saved, authToken);
    }

    public TaskResponse updateTask(Long id, UpdateTaskRequest request, String username, String role, String authToken) {
        Task task = findTaskOrThrow(id);
        enforceOwnerOrAdmin(task, username, role, "update");

        if (request.getAssigneeId() != null && !request.getAssigneeId().equals(task.getAssigneeId())) {
            boolean exists = userServiceClient.userExists(request.getAssigneeId(), authToken);
            if (!exists) {
                throw new IllegalArgumentException("Assignee user not found: " + request.getAssigneeId());
            }
            task.setAssigneeId(request.getAssigneeId());
        }

        if (request.getTitle() != null) task.setTitle(request.getTitle());
        if (request.getDescription() != null) task.setDescription(request.getDescription());
        if (request.getStatus() != null) task.setStatus(request.getStatus());
        if (request.getPriority() != null) task.setPriority(request.getPriority());

        Task updated = taskRepository.save(task);
        log.info("Task updated: id={}, by={}", updated.getId(), username);
        return toResponseWithUserDetails(updated, authToken);
    }

    public void deleteTask(Long id, String username, String role) {
        Task task = findTaskOrThrow(id);
        enforceOwnerOrAdmin(task, username, role, "delete");
        taskRepository.delete(task);
        log.info("Task deleted: id={}, by={}", id, username);
    }

    public boolean isTaskOwner(Long taskId, String username) {
        return taskRepository.findById(taskId)
                .map(task -> task.getCreatedBy().equals(username))
                .orElse(false);
    }

    private Task findTaskOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Task not found with id: " + id));
    }

    private void enforceOwnerOrAdmin(Task task, String username, String role, String action) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(role);
        boolean isOwner = task.getCreatedBy().equals(username);
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("Only the task owner or an admin can " + action + " this task");
        }
    }

    private TaskResponse toResponse(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .status(task.getStatus())
                .priority(task.getPriority())
                .assigneeId(task.getAssigneeId())
                .createdBy(task.getCreatedBy())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }

    private TaskResponse toResponseWithUserDetails(Task task, String authToken) {
        TaskResponse response = toResponse(task);
        if (task.getAssigneeId() != null && authToken != null) {
            Optional<UserResponse> user = userServiceClient.getUserById(task.getAssigneeId(), authToken);
            user.ifPresent(u -> response.setAssigneeUsername(u.getUsername()));
        }
        return response;
    }
}
