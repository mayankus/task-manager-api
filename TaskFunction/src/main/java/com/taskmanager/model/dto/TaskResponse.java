package com.taskmanager.model.dto;

import com.taskmanager.model.TaskItem;

/**
 * DTO — what clients see in API responses.
 * Hides internal DynamoDB fields (pk, sk, entityType, ttl).
 */
public class TaskResponse {
    private String taskId;
    private String boardId;
    private String title;
    private String description;
    private String status;
    private String assigneeId;
    private String dueDate;
    private String visibility;
    private String createdAt;
    private String createdBy;

    /**
     * Static factory method — converts TaskItem to TaskResponse.
     * CONCEPT: Static factory method
     * Instead of a constructor, we use a named static method.
     * More readable: TaskResponse.from(taskItem) vs new TaskResponse(taskItem)
     * Can return null or throw meaningful exceptions.
     */
    public static TaskResponse from(TaskItem item) {
        TaskResponse dto = new TaskResponse();
        dto.taskId      = item.getTaskId();
        dto.boardId     = item.getBoardId();
        dto.title       = item.getTitle();
        dto.description = item.getDescription();
        dto.status      = item.getStatus() != null
                ? item.getStatus().name() : null;
        dto.assigneeId  = item.getAssigneeId();
        dto.dueDate     = item.getDueDate();
        dto.visibility  = item.getVisibility() != null
                ? item.getVisibility().name() : null;
        dto.createdAt   = item.getCreatedAt();
        dto.createdBy   = item.getCreatedBy();
        return dto;
    }
    // Getters only — responses are read-only


    public String getTaskId() {
        return taskId;
    }

    public String getBoardId() {
        return boardId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public String getAssigneeId() {
        return assigneeId;
    }

    public String getDueDate() {
        return dueDate;
    }

    public String getVisibility() {
        return visibility;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }
}
