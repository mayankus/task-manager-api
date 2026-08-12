package com.taskmanager.service;

import com.taskmanager.model.*;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.util.EntityPrefix;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class TaskService {

    private final TaskRepository repository;
    private final BoardService boardService;

    public TaskService(TaskRepository repository, BoardService boardService) {
        this.repository = repository;
        this.boardService = boardService;
    }

    public TaskItem createTask(String boardId, String createdByUserId,
                               String title, String description,
                               String assigneeId, String dueDate,
                               Visibility visibility) {

        // Authorization: must be at least MEMBER to create tasks
        boardService.requireBoardAccess(boardId, createdByUserId, MemberRole.MEMBER);

        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("Task title cannot be empty");
        }

        String taskId = UUID.randomUUID().toString();
        String now = Instant.now().toString();

        TaskItem task = new TaskItem();
        task.setPk(EntityPrefix.board(boardId));
        task.setSk(EntityPrefix.task(taskId));
        task.setEntityType("TASK");
        task.setTaskId(taskId);
        task.setBoardId(boardId);
        task.setTitle(title.trim());
        task.setDescription(description);
        task.setStatus(TaskStatus.TODO);
        task.setAssigneeId(assigneeId);
        task.setDueDate(dueDate);
        task.setVisibility(visibility != null ? visibility : Visibility.TEAM);
        task.setCreatedAt(now);
        task.setCreatedBy(createdByUserId);

        repository.createTask(task);
        return task;
    }

    public List<TaskItem> getBoardTasks(String boardId, String requestingUserId) {
        // Authorization: must be at least VIEWER
        boardService.requireBoardAccess(boardId, requestingUserId, MemberRole.VIEWER);
        return repository.getTasksByBoard(boardId);
    }

    public void updateTaskStatus(String boardId, String taskId,
                                 String requestingUserId, TaskStatus newStatus) {
        // Authorization: must be at least MEMBER to update
        boardService.requireBoardAccess(boardId, requestingUserId, MemberRole.MEMBER);

        // Verify task exists
        Optional<TaskItem> existing = repository.getTask(boardId, taskId);
        if (existing.isEmpty()) {
            throw new IllegalArgumentException("Task not found");
        }

        repository.updateTaskStatus(boardId, taskId, newStatus);
    }

    public List<TaskItem> getMyTasks(String userId) {
        return repository.getTasksByAssignee(userId);
    }
}