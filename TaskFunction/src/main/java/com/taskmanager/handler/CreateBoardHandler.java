package com.taskmanager.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.taskmanager.model.BoardItem;
import com.taskmanager.model.Visibility;
import com.taskmanager.model.dto.BoardResponse;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.service.BoardService;
import com.taskmanager.util.Logger;

import java.util.Map;

public class CreateBoardHandler extends BaseHandler
        implements RequestHandler<APIGatewayProxyRequestEvent,
        APIGatewayProxyResponseEvent> {
    private final BoardService boardService;

    /**
     * CONCEPT: Constructor initialises all dependencies once.
     * TaskRepository → BoardService → Handler
     * Each layer only knows about the layer directly below it.
     */
    public CreateBoardHandler() {
        TaskRepository repository = new TaskRepository();
        this.boardService = new BoardService(repository);
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(
            APIGatewayProxyRequestEvent input, Context context) {
        Logger logger = new Logger(context.getLogger(),
                "CreateBoardHandler");
        try {
            // Step 1: Extract userId from JWT token
            String userId = extractUserId(input);
            if (userId == null) {
                logger.warn("auth_failed", Logger.fields(
                        "reason", "userId not found in token"
                ));
                return forbidden("Authentication Required.");
            }

            // Step 2: Parse request body
            Map<String, String> body = parseBody(input, Map.class);
            String boardName = body.get("boardName");
            String description = body.get("description");
            String visibilityString = body.get("visibility");

            // Step 3: Parse visibility enum safely
            Visibility visibility = null;
            if (visibilityString != null) {
                try{
                    visibility = Visibility.valueOf(visibilityString.toUpperCase());
                } catch (IllegalArgumentException e){
                    return badRequest("Invalid visibility. Use : PUBLIC, TEAM, PRIVATE.");
                }
            }
            // Step 4: Call service
            BoardItem board = boardService.createBoard(
                    userId, boardName, description, visibility);
            logger.info("board_created", Logger.fields(
                    "userId", userId,
                    "boardId", board.getBoardId(),
                    "boardName", board.getBoardName(),
                    "visibility", board.getVisibility().toString()
            ));
            return created(BoardResponse.from(board));
        } catch (IllegalArgumentException e) {
            logger.warn("board_validation_failed", Logger.fields(
                    "reason", e.getMessage()
            ));
          return badRequest(e.getMessage());
        } catch (Exception e) {
            logger.error("board_creation_failed", Logger.fields(
                    "reason", e.getMessage()), e);
            return internalError("Failed to create board");
        }
    }
}
