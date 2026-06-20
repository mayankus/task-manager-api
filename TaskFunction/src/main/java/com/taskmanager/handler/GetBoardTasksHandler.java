package com.taskmanager.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.taskmanager.model.TaskItem;
import com.taskmanager.model.dto.TaskResponse;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.service.BoardService;
import com.taskmanager.service.TaskService;
import com.taskmanager.util.Logger;

import java.util.List;
import java.util.stream.Collectors;

public class GetBoardTasksHandler extends BaseHandler
            implements RequestHandler<APIGatewayProxyRequestEvent,
            APIGatewayProxyResponseEvent> {

    private final TaskService taskService;

    public GetBoardTasksHandler() {
        TaskRepository repository = new TaskRepository();
        BoardService boardService = new BoardService(repository);
        this.taskService = new TaskService(repository, boardService);
    }


    @Override
    public APIGatewayProxyResponseEvent handleRequest(
            APIGatewayProxyRequestEvent input, Context context) {
        Logger logger = new Logger(context.getLogger(),
                "GetBoardTasksHandler");
        String userId = null;
        String boardId = null;
        try {
            userId = extractUserId(input);
            if (userId == null) {
                logger.warn("auth_failed", Logger.fields(
                        "reason", "userId not found in token"
                ));
                return forbidden("Authentication Required");
            }

            boardId = getPathParam(input, "boardId");
            if (boardId == null) {
                logger.warn("board_validation_failed", Logger.fields(
                        "reason", "boardId not found"
                ));
                return badRequest("boardId is required.");
            }

            List<TaskItem> taskItemList = taskService.getBoardTasks(boardId, userId);
            logger.info("tasks_fetched", Logger.fields(
                    "userId", userId,
                    "boardId", boardId,
                    "count", taskItemList.size()
            ));
            List<TaskResponse> response = taskItemList.stream()
                    .map(TaskResponse::from)
                    .toList();
            return ok(response);
        } catch (SecurityException e) {
            logger.warn("access_denied", Logger.fields(
                    "userId", userId,
                    "boardId", boardId,
                    "reason", e.getMessage()
            ));
            return forbidden(e.getMessage());
        } catch (Exception e) {
            logger.error("task_fetching_failed", Logger.fields(
                    "reason", e.getMessage()), e);
            return internalError("Failed to fetch tasks.");
        }
    }
}
