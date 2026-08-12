package com.taskmanager.util;

/**
 * Single source of truth for all entity key prefixes.
 * If we ever need to change a prefix format, we change it
 * in exactly ONE place, and every usage across the codebase
 * updates automatically.
 */
public final class EntityPrefix {

    // Private constructor — this class should never be instantiated
    // It only holds static constants, like a namespace
    private EntityPrefix() {}

    public static final String USER   = "USER#";
    public static final String BOARD  = "BOARD#";
    public static final String TASK   = "TASK#";
    public static final String MEMBER = "MEMBER#";
    public static final String PROFILE = "PROFILE";

    /**
     * Helper methods — build a full key from raw ID.
     * Even better than just constants — encapsulates the
     * "+" concatenation logic too.
     */
    public static String user(String userId) {
        return USER + userId;
    }

    public static String board(String boardId) {
        return BOARD + boardId;
    }

    public static String task(String taskId) {
        return TASK + taskId;
    }

    public static String member(String userId) {
        return MEMBER + userId;
    }
}