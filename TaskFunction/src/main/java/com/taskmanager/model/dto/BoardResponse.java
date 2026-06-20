package com.taskmanager.model.dto;

import com.taskmanager.model.BoardItem;

public class BoardResponse {
    private String boardId;
    private String boardName;
    private String description;
    private String visibility;
    private String ownerId;
    private String createdAt;
    private Integer memberCount;

    public static BoardResponse from(BoardItem item) {
        BoardResponse dto = new BoardResponse();
        dto.boardId     = item.getBoardId();
        dto.boardName   = item.getBoardName();
        dto.description = item.getDescription();
        dto.visibility  = item.getVisibility() != null
                ? item.getVisibility().name() : null;
        dto.ownerId     = item.getOwnerId();
        dto.createdAt   = item.getCreatedAt();
        dto.memberCount = item.getMemberCount();
        return dto;
    }

    public String getBoardId() {
        return boardId;
    }

    public String getBoardName() {
        return boardName;
    }

    public String getDescription() {
        return description;
    }

    public String getVisibility() {
        return visibility;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public Integer getMemberCount() {
        return memberCount;
    }
}
