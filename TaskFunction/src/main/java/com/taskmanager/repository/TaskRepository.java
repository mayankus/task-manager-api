package com.taskmanager.repository;


import com.taskmanager.model.*;
import com.taskmanager.util.EntityPrefix;
import software.amazon.awssdk.enhanced.dynamodb.*;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class TaskRepository {

    private final DynamoDbEnhancedClient enhancedClient;
    private final DynamoDbClient dynamoDbClient;
    private final DynamoDbTable<TaskItem> taskTable;
    private final DynamoDbTable<BoardItem> boardTable;
    private final DynamoDbTable<UserItem> userTable;
    private final DynamoDbTable<MemberItem> memberTable;
    private final String tableName;

    public TaskRepository() {
        String endpoint = System.getenv("DYNAMODB_ENDPOINT");
        tableName = System.getenv("TABLE_NAME") != null
                ? System.getenv("TABLE_NAME") : "task-manager";
        dynamoDbClient = buildDynamoDbClient(endpoint);
        enhancedClient = DynamoDbEnhancedClient.builder()
                .dynamoDbClient(dynamoDbClient)
                .build();

        /**
         * CONCEPT: Multiple table handles, one physical table
         * All four point to the SAME DynamoDB table.
         * Different TableSchemas tell the Enhanced Client
         * how to map each entity type to/from DynamoDB items.
         *
         * Think of it as four different "lenses" on the same table.
         */
        taskTable   = enhancedClient.table(tableName, TableSchema.fromBean(TaskItem.class));
        boardTable  = enhancedClient.table(tableName, TableSchema.fromBean(BoardItem.class));
        userTable   = enhancedClient.table(tableName, TableSchema.fromBean(UserItem.class));
        memberTable = enhancedClient.table(tableName, TableSchema.fromBean(MemberItem.class));
    }
    private DynamoDbClient buildDynamoDbClient(String endpoint){
        if (endpoint != null && !endpoint.isEmpty()){
            return DynamoDbClient.builder()
                    .endpointOverride(URI.create(endpoint))
                    .build();
        }
        return DynamoDbClient.builder().build();
    }

    // ─────────────────────────────────────────────────────────
    // BOARD OPERATIONS
    // ─────────────────────────────────────────────────────────

    /**
     * Creates a board AND adds the creator as OWNER — atomically.
     *
     * CONCEPT: Transaction
     * Both writes must succeed or both fail.
     * If we wrote board but failed membership → data corruption.
     * Transaction prevents this.
     */
    public void createBoard(BoardItem board, MemberItem ownerMembership){
        /**
         * We use the low-level transactWriteItems here because
         * the Enhanced Client's transaction API requires all items
         * to use the same TableSchema — but we're writing two
         * different entity types.
         *
         * Low-level client accepts raw AttributeValue maps,
         * so we convert our objects manually.
         */
        Map<String, AttributeValue> boardAttributes = boardToAttributeMap(board);
        Map<String, AttributeValue> memberAttributes = memberToAttributeMap(ownerMembership);

        TransactWriteItemsRequest request = TransactWriteItemsRequest.builder()
                .transactItems(
                        TransactWriteItem.builder()
                                .put(Put.builder()
                                        .tableName(tableName)
                                        .item(boardAttributes)
                                        .conditionExpression("attribute_not_exists(pk)")
                                        .build())
                                .build(),
                        TransactWriteItem.builder()
                                .put(Put.builder()
                                        .tableName(tableName)
                                        .item(memberAttributes)
                                        .build())
                                .build()
                )
                .build();
        dynamoDbClient.transactWriteItems(request);
    }

    /**
     * Get all boards for a user.
     * Query: PK = "USER#userId" AND SK begins_with "BOARD#"
     */
    public List<BoardItem> getBoardsByUser(String userId) {
        QueryConditional queryConditional = QueryConditional
                .sortBeginsWith(Key.builder()
                        .partitionValue(EntityPrefix.user(userId))
                        .sortValue(EntityPrefix.BOARD)
                        .build());
        return boardTable.query(queryConditional)
                .stream()
                .flatMap(page ->page.items().stream())
                .collect(Collectors.toList());
    }

    // ─────────────────────────────────────────────────────────
    // TASK OPERATIONS
    // ─────────────────────────────────────────────────────────

    /**
     * Creates a task.
     * Simple putItem — tasks don't require transactions (single item).
     */
    public void createTask(TaskItem task) {
        taskTable.putItem(task);
    }

    /**
     * Get all tasks in a board.
     * Query: PK = "BOARD#boardId" AND SK begins_with "TASK#"
     */
    public List<TaskItem> getTasksByBoard(String boardId) {
        QueryConditional queryConditional = QueryConditional
                .sortBeginsWith(Key.builder()
                        .partitionValue(EntityPrefix.board(boardId))
                        .sortValue(EntityPrefix.TASK)
                        .build());
        return taskTable.query(queryConditional)
                .stream()
                .flatMap(page -> page.items().stream())
                .collect(Collectors.toList());
    }

    /**
     * Get all tasks assigned to a user.
     * Uses GSI1: AssigneeIndex
     * PK = assigneeId, sorted by dueDate
     */
    public List<TaskItem> getTasksByAssignee(String assigneeId) {
        DynamoDbIndex<TaskItem> index = taskTable.index("AssigneeIndex");

        QueryConditional queryConditional = QueryConditional
                .keyEqualTo(Key.builder()
                        .partitionValue(assigneeId)
                        .build());
        return index.query(queryConditional)
                .stream()
                .flatMap(page -> page.items().stream())
                .collect(Collectors.toList());
    }

    /**
     * Get tasks by board + status.
     * Uses GSI2: BoardStatusIndex
     */
    public List<TaskItem> getTasksByBoardAndStatus(String boardId, TaskStatus status) {
        DynamoDbIndex<TaskItem> index = taskTable.index("BoardStatusIndex");

        QueryConditional queryConditional = QueryConditional
                .keyEqualTo(Key.builder()
                        .partitionValue(boardId)
                        .sortValue(status.name())
                        .build());

        return index.query(queryConditional)
                .stream()
                .flatMap(page -> page.items().stream())
                .collect(Collectors.toList());
    }

    /**
     * Update task status.
     *
     * CONCEPT: updateItem vs putItem
     * putItem    → replaces the ENTIRE item
     * updateItem → changes ONLY specified attributes
     *
     * For status update, we only want to change status + updatedAt.
     * putItem would require sending ALL fields — wasteful and risky
     * (could accidentally null out fields you didn't send).
     * updateItem is safer and more efficient for partial updates.
     */
    public void updateTaskStatus(String boardId, String taskId, TaskStatus newStatus) {
        TaskItem task = new TaskItem();
        task.setPk(EntityPrefix.board(boardId));
        task.setSk(EntityPrefix.task(taskId));
        task.setStatus(newStatus);

        taskTable.updateItem(r -> r.item(task).ignoreNulls(true));
    }

    // ─────────────────────────────────────────────────────────
    // MEMBER OPERATIONS
    // ─────────────────────────────────────────────────────────

    /**
     * Get all members of a board.
     * Query: PK = "BOARD#boardId" AND SK begins_with "MEMBER#"
     */
    public List<MemberItem> getBoardMembers(String boardId) {
        QueryConditional queryConditional = QueryConditional
                .sortBeginsWith(Key.builder()
                        .partitionValue("BOARD#" + boardId)
                        .sortValue("MEMBER#")
                        .build());

        return memberTable.query(queryConditional)
                .stream()
                .flatMap(page -> page.items().stream())
                .collect(Collectors.toList());
    }

    /**
     * Check if a user is a member of a board.
     * Used for authorization checks.
     */
    public Optional<MemberItem> getMembership(String boardId, String userId) {
        Key key = Key.builder()
                .partitionValue(EntityPrefix.board(boardId))
                .sortValue(EntityPrefix.member(userId))
                .build();

        return Optional.ofNullable(memberTable.getItem(key));
    }

    // ─────────────────────────────────────────────────────────
    // USER OPERATIONS
    // ─────────────────────────────────────────────────────────

    public void createUser(UserItem user) {
        userTable.putItem(r -> r
                .item(user)
                .conditionExpression(Expression.builder()
                        .expression("attribute_not_exists(pk)")
                        .build()));
    }

    public Optional<UserItem> getUser(String userId) {
        Key key = Key.builder()
                .partitionValue("USER#" + userId)
                .sortValue("PROFILE")
                .build();

        return Optional.ofNullable(userTable.getItem(key));
    }


    // ─────────────────────────────────────────────────────────
    // HELPER METHODS — Convert objects to DynamoDB attribute maps
    // ─────────────────────────────────────────────────────────
    private Map<String, AttributeValue> boardToAttributeMap(BoardItem board) {
        Map<String, AttributeValue> map = new HashMap<>();
        map.put("pk", av(board.getPk()));
        map.put("sk", av(board.getSk()));
        map.put("entityType", av(board.getEntityType()));
        map.put("boardId", av(board.getBoardId()));
        map.put("boardName", av(board.getBoardName()));
        map.put("ownerId", av(board.getOwnerId()));
        map.put("visibility", av(board.getVisibility().name()));
        map.put("createdAt", av(board.getCreatedAt()));
        if(board.getDescription() != null) {
            map.put("description", av(board.getDescription()));
        }
        if (board.getMemberCount() != null) {
            map.put("memberCount", AttributeValue.builder()
                    .n(board.getMemberCount().toString())
                    .build());
        }
        return map;
    }

    private Map<String, AttributeValue> memberToAttributeMap(MemberItem member) {
        Map<String, AttributeValue> map = new HashMap<>();
        map.put("pk", av(member.getPk()));
        map.put("sk", av(member.getSk()));
        map.put("entityType", av(member.getEntityType()));
        map.put("boardId", av(member.getBoardId()));
        map.put("userId", av(member.getUserId()));
        map.put("role", av(member.getRole().name()));
        map.put("joinedAt", av(member.getJoinedAt()));
        return map;
    }
    private AttributeValue av(String value){
        return AttributeValue.builder().s(value).build();
    }

    /**
     * Get a single task by boardId + taskId.
     * Uses main table: PK = "BOARD#boardId", SK = "TASK#taskId"
     */
    public Optional<TaskItem> getTask(String boardId, String taskId) {
        Key key = Key.builder()
                .partitionValue(EntityPrefix.board(boardId))
                .sortValue(EntityPrefix.task(taskId))
                .build();

        return Optional.ofNullable(taskTable.getItem(key));
    }
}
