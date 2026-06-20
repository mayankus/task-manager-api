package com.taskmanager.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.taskmanager.model.TaskItem;
import com.taskmanager.model.Visibility;
import com.taskmanager.model.dto.TaskResponse;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.service.BoardService;
import com.taskmanager.service.TaskService;
import com.taskmanager.util.Logger;

import java.util.Map;

public class CreateTaskHandler extends BaseHandler
        implements RequestHandler<APIGatewayProxyRequestEvent,
        APIGatewayProxyResponseEvent> {

    private final TaskService taskService;

    public CreateTaskHandler() {
        TaskRepository repository = new TaskRepository();
        BoardService boardService = new BoardService(repository);
        this.taskService = new TaskService(repository, boardService);
    }


    @Override
    public APIGatewayProxyResponseEvent handleRequest(
            APIGatewayProxyRequestEvent input, Context context) {
        Logger logger = new Logger(context.getLogger(),
                "CreateTaskHandler");
        String userId = null;
        String boardId = null;
        try {
            // 1. Extract userId from JWT token
            userId = extractUserId(input);
            if (userId == null) {
                logger.warn("auth_failed", Logger.fields(
                        "reason", "userId not found in token"
                ));
                return forbidden("Authentication Required.");
            }
            // 2. Get boardId from path parameters → getPathParam(input, "boardId")
            boardId = getPathParam(input, "boardId");
            if (boardId == null) {
                logger.warn("board_validation_failed", Logger.fields(
                        "reason", "boardId not found"
                ));
                return badRequest("boardId is required.");
            }

            // 3. Parse body: title, description, assigneeId, dueDate, visibility
            Map<String, String> body = parseBody(input, Map.class);
            String title = body.get("title");
            String description = body.get("description");
            String assigneeId = body.get("assigneeId");
            String dueDate = body.get("dueDate");
            String visibilityString = body.get("visibility");

            // 4. Parse visibility enum safely
            Visibility visibility = null;
            if (visibilityString != null) {
                try {
                    visibility = Visibility.valueOf(visibilityString.toUpperCase());
                } catch (IllegalArgumentException e) {
                    return badRequest("Invalid visibility. Use : PUBLIC, TEAM, PRIVATE.");
                }
            }
            // 5. Call taskService.createTask
            TaskItem taskItem = taskService.createTask(
                    boardId, userId, title, description,
                    assigneeId, dueDate, visibility);
            logger.info("task_created", Logger.fields(
                    "userId", userId,
                    "boardId", boardId,
                    "taskId", taskItem.getTaskId(),
                    "taskTitle", title,
                    "description", description,
                    "assigneeId", assigneeId,
                    "dueDate", dueDate,
                    "visibility", visibility
            ));

            // 6. Return 201 with created task
            return created(TaskResponse.from(taskItem));
        } catch (IllegalArgumentException e ) {
            return badRequest(e.getMessage());
        } catch (SecurityException e) {
            logger.warn("access_denied", Logger.fields(
                    "userId", userId,
                    "boardId", boardId,
                    "reason", e.getMessage()
            ));
            return forbidden(e.getMessage());
        } catch (Exception e) {
            logger.error("task_creation_failed", Logger.fields(
                    "reason", e.getMessage()), e);
            return internalError("Failed to create task.");
        }
    }
}
