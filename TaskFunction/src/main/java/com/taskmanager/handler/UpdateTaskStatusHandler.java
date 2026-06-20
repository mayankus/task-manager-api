package com.taskmanager.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.service.BoardService;
import com.taskmanager.service.TaskService;
import com.taskmanager.model.TaskStatus;
import com.taskmanager.util.Logger;

import java.util.Map;

public class UpdateTaskStatusHandler extends BaseHandler
            implements RequestHandler<APIGatewayProxyRequestEvent,
            APIGatewayProxyResponseEvent> {

    private final TaskService taskService;

    public UpdateTaskStatusHandler() {
        TaskRepository repository = new TaskRepository();
        BoardService service = new BoardService(repository);
        this.taskService = new TaskService(repository, service);
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(
            APIGatewayProxyRequestEvent input, Context context) {
        Logger logger = new Logger(context.getLogger(),
                "UpdateTaskStatusHandler");
        String userId = null;
        String boardId = null;
        String taskId = null;
       try {
           userId = extractUserId(input);
           if (userId == null) {
               logger.warn("auth_failed", Logger.fields(
                       "reason", "userId not found in token"
               ));
               return forbidden("Authentication Required.");
           }
           boardId = getPathParam(input, "boardId");
           if (boardId == null) {
               logger.warn("board_validation_failed", Logger.fields(
                       "reason", "boardId not found"
               ));
               return badRequest("boardId is required.");
           }
           taskId = getPathParam(input, "taskId");
           if (taskId == null) {
               logger.warn("taskId_validation_failed", Logger.fields(
                       "reason", "taskId not found"
               ));
               return badRequest("taskId is required.");
           }
           Map<String, String> body = parseBody(input, Map.class);
           String status = body.get("status");
           if (status == null) {
               logger.warn("status_validation_failed", Logger.fields(
                       "reason", "status not found"
               ));
               return badRequest("status is required.");
           }
           TaskStatus taskStatus;
           try {
               taskStatus = TaskStatus.valueOf(status.toUpperCase());
           } catch (IllegalArgumentException e) {
               logger.warn("invalid_task_status", Logger.fields(
                       "reason", "task status not found"
               ));
               return badRequest("Invalid Task Status. Use : TODO, IN_PROGRESS, DONE");
           }

           taskService.updateTaskStatus(boardId, taskId, userId, taskStatus);

           return ok("Status updated successfully");
       } catch (IllegalArgumentException e) {
           return badRequest(e.getMessage());
       } catch (SecurityException e) {
           logger.warn("access_denied", Logger.fields(
                   "userId", userId,
                   "boardId", boardId,
                   "taskId", taskId,
                   "reason", e.getMessage()
           ));
           return forbidden(e.getMessage());
       } catch (Exception e) {
           logger.error("task_updation_failed", Logger.fields(
                   "reason", e.getMessage()), e);
           return internalError("Failed to update task Status.");
       }
    }
}
