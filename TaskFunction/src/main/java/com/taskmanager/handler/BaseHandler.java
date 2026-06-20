package com.taskmanager.handler;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.HashMap;
import java.util.Map;

/**
 * CONCEPT: Abstract Base Class
 * Contains common logic shared by ALL handlers.
 * Handlers extend this class to inherit shared behaviour.
 *
 * This avoids duplicating response building, JSON parsing,
 * and error handling in every single handler.
 *
 * Abstract = cannot be instantiated directly.
 * Only concrete subclasses (CreateBoardHandler etc) are used.
 */
public abstract class BaseHandler {

    protected final ObjectMapper objectMapper;

    protected BaseHandler() {
        this.objectMapper = new ObjectMapper()
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
    }

    // ── Response Builders ─────────────────────────────────────

    protected APIGatewayProxyResponseEvent ok(Object body) {
        return response(200, body);
    }

    protected APIGatewayProxyResponseEvent created(Object body) {
        return response(201, body);
    }

    protected APIGatewayProxyResponseEvent badRequest(String message) {
        return response(400, Map.of("error", message));
    }

    protected APIGatewayProxyResponseEvent forbidden(String message) {
        return response(403, Map.of("error", message));
    }

    protected APIGatewayProxyResponseEvent notFound(String message) {
        return response(404, Map.of("error", message));
    }

    protected APIGatewayProxyResponseEvent internalError(String message) {
        return response(500, Map.of("error", message));
    }

    private APIGatewayProxyResponseEvent response(int statusCode, Object body) {
        try {
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("Access-Control-Allow-Origin", "*"); // CORS for frontend

            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(statusCode)
                    .withHeaders(headers)
                    .withBody(objectMapper.writeValueAsString(body));
        } catch (Exception e) {
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(500)
                    .withBody("{\"error\":\"Response serialization failed\"}");
        }
    }

    // ── Request Helpers ───────────────────────────────────────

    /**
     * Extracts userId from the JWT token claims.
     * API Gateway validates the token and passes claims
     * in the request context automatically.
     *
     * CONCEPT: JWT Claims in API Gateway
     * When Cognito authorizer is attached to API Gateway:
     *   1. API Gateway intercepts the request
     *   2. Validates the JWT token signature
     *   3. Extracts claims (userId, email etc)
     *   4. Passes them to Lambda in requestContext
     *   Lambda never sees the raw token — only the verified claims ✅
     */
    protected String extractUserId(APIGatewayProxyRequestEvent input) {
        // LOCAL DEVELOPMENT: use hardcoded test user
        // AWS_SAM_LOCAL is automatically set to "true" by SAM CLI
        String samLocal = System.getenv("AWS_SAM_LOCAL");
        if ("true".equals(samLocal)) {
            String localUserId = System.getenv("LOCAL_USER_ID");
            if (localUserId != null && !localUserId.isEmpty()) {
                return localUserId;
            }
        }
        try {
            Map<String, Object> authorizer = (Map<String, Object>)
                    input.getRequestContext().getAuthorizer();

            Map<String, Object> claims = (Map<String, Object>)
                    authorizer.get("claims");

            return (String) claims.get("sub"); // "sub" = Cognito userId
        } catch (Exception e) {
            return null;
        }
    }

    protected String getPathParam(APIGatewayProxyRequestEvent input, String param) {
        if (input.getPathParameters() == null) return null;
        return input.getPathParameters().get(param);
    }

    protected <T> T parseBody(APIGatewayProxyRequestEvent input, Class<T> clazz)
            throws Exception {
        return objectMapper.readValue(input.getBody(), clazz);
    }
}