package com.taskmanager.service;

import com.taskmanager.model.BoardItem;
import com.taskmanager.model.MemberItem;
import com.taskmanager.model.MemberRole;
import com.taskmanager.model.Visibility;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.util.EntityPrefix;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class BoardService {
    private final TaskRepository repository;

    public BoardService(TaskRepository repository) {
        this.repository = repository;
    }

    /**
     * Creates a new board with the requesting user as OWNER.
     * CONCEPT: UUID
     * Universally Unique Identifier — 128-bit random ID.
     * Format: "550e8400-e29b-41d4-a716-446655440000"
     * Collision probability: astronomically low.
     * Used when you need a unique ID without a central counter.
     * Why not sequential IDs (1, 2, 3...)?
     * → Requires a counter → single point of failure
     * → Reveals how many boards exist (security issue)
     * → Hard to generate in distributed systems
     * UUID solves all three ✅
     */
    public BoardItem createBoard(String userId, String boardName,
                                 String description, Visibility visibility) {
        // Validate inputs
        if (boardName == null || boardName.trim().isEmpty()) {
            throw new IllegalArgumentException("Board name cannot be empty");
        }
        if (boardName.length() > 100) {
            throw new IllegalArgumentException("Board name too long (max 100 chars allowed)");
        }

        String boardId = UUID.randomUUID().toString();
        String now = Instant.now().toString();

        // Build the board item
        BoardItem board = new BoardItem();
        board.setPk(EntityPrefix.user(userId));
        board.setSk(EntityPrefix.board(boardId));
        board.setEntityType("BOARD");
        board.setBoardId(boardId);
        board.setBoardName(boardName.trim());
        board.setDescription(description);
        board.setOwnerId(userId);
        board.setVisibility(visibility != null ? visibility : Visibility.TEAM);
        board.setCreatedAt(now);
        board.setMemberCount(1);

        // Build the owner membership item
        MemberItem ownerMembership = new MemberItem();
        ownerMembership.setPk(EntityPrefix.board(boardId));
        ownerMembership.setSk(EntityPrefix.member(userId));
        ownerMembership.setEntityType("MEMBER");
        ownerMembership.setBoardId(boardId);
        ownerMembership.setUserId(userId);
        ownerMembership.setRole(MemberRole.OWNER);
        ownerMembership.setJoinedAt(now);

        // Save both atomically
        repository.createBoard(board, ownerMembership);

        return board;
    }

    /**
     * Get all boards a user is a member of.
     */
    public List<BoardItem> getUserBoards(String userId) {
        return repository.getBoardsByUser(userId);
    }

    /**
     * AUTHORIZATION CHECK
     * Verifies a user has at least the required role on a board.
     * This is called before any board operation.
     * If user is not a member → throw exception → handler returns 403.
     */
    public MemberItem requireBoardAccess(String boardId, String userId,
                                         MemberRole minimumRole) {
        Optional<MemberItem> membership = repository.getMembership(boardId, userId);

        if (membership.isEmpty()) {
            throw new SecurityException("User is not a member of this board");
        }

        MemberItem member = membership.get();

        /**
         * Role hierarchy: OWNER > MEMBER > VIEWER
         * ordinal() returns the position in enum declaration (0, 1, 2...)
         * Lower ordinal = higher privilege
         * OWNER.ordinal()  = 0 (highest)
         * MEMBER.ordinal() = 1
         * VIEWER.ordinal() = 2 (lowest)
         * If user's role ordinal > minimum role ordinal
         * → user has LESS privilege than required → deny
         */
        if (member.getRole().ordinal() > minimumRole.ordinal()) {
            throw new SecurityException(
                    "Insufficient permissions. Required: " + minimumRole +
                            ", Found: " + member.getRole()
            );
        }
        return member;
    }
}
