package com.devboard.task.dto;

import com.devboard.task.entity.Priority;
import com.devboard.task.entity.TaskStatus;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateTaskRequest {

    @Size(min = 3, max = 255, message = "Title must be 3-255 characters")
    private String title;

    private String description;

    private TaskStatus status;

    private Priority priority;

    private Long assigneeId;
}
