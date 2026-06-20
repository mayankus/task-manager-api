package com.taskmanager.model;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.*;

@DynamoDbBean
public class TaskItem {
    private String pk;
    private String sk;
    private String entityType;
    private String taskId;
    private String boardId;
    private String title;
    private String description;
    private TaskStatus status;       // TODO, IN_PROGRESS, DONE
    private String assigneeId;
    private String dueDate;      // ISO 8601 string
    private Visibility visibility;   // PUBLIC, TEAM, PRIVATE
    private String createdAt;
    private String createdBy;
    private Long ttl;

    @DynamoDbPartitionKey
    public String getPk() { return  pk; }
    public void setPk(String pk) { this.pk = pk; }

    @DynamoDbSortKey
    public String getSk() { return sk; }
    public void setSk(String sk) { this.sk = sk; }

    /**
     * GSI1: AssigneeIndex
     * Allows query: "all tasks assigned to this person"
     * PK of GSI1 = assigneeId
     * SK of GSI1 = dueDate (so results are sorted by due date)
     */
    @DynamoDbSecondaryPartitionKey(indexNames = "AssigneeIndex")
    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

    @DynamoDbSecondarySortKey(indexNames = "AssigneeIndex")
    public String getDueDate() { return dueDate; }
    public void setDueDate(String dueDate) { this.dueDate = dueDate; }

    /**
     * GSI2: BoardStatusIndex
     * Allows query: "all tasks in this board with this status"
     * PK of GSI2 = boardId
     * SK of GSI2 = status
     */
    @DynamoDbSecondaryPartitionKey(indexNames = "BoardStatusIndex")
    public String getBoardId() { return boardId; }
    public void setBoardId(String boardId) { this.boardId = boardId; }

    @DynamoDbSecondarySortKey(indexNames = "BoardStatusIndex")
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Visibility getVisibility() {
        return visibility;
    }

    public void setVisibility(Visibility visibility) {
        this.visibility = visibility;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Long getTtl() {
        return ttl;
    }

    public void setTtl(Long ttl) {
        this.ttl = ttl;
    }
}

