package com.taskmanager.util;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Structured JSON logger for Lambda functions.
 * Outputs logs as JSON so CloudWatch can index and filter them.
 */
public class Logger {
   private static final ObjectMapper MAPPER = new ObjectMapper();
   private final LambdaLogger lambdaLogger;
   private final String functionName;

    public Logger(LambdaLogger lambdaLogger, String functionName) {
        this.lambdaLogger = lambdaLogger;
        this.functionName = functionName;
    }
    public void info(String event, Map<String, Object> fields) {
        log("INFO", event, fields, null);
    }

    public void warn(String event, Map<String, Object> fields) {
        log("WARN", event, fields, null);
    }

    public void error(String event, Map<String, Object> fields, Exception e) {
        if (e != null) {
            fields.put("errorType", e.getClass().getSimpleName());
            fields.put("errorMessage", e.getMessage());
        }
        log("ERROR", event, fields, e);
    }

    private void log(String level, String event,
                     Map<String, Object> fields, Exception e) {
        try {
            Map<String, Object> logEntry = new HashMap<>(fields);
            logEntry.put("level", level);
            logEntry.put("event", event);
            logEntry.put("function", functionName);
            logEntry.put("timestamp", Instant.now().toString());

            lambdaLogger.log(MAPPER.writeValueAsString(logEntry) + "\n");
        } catch (Exception ex) {
            lambdaLogger.log("LOG_ERROR: " + ex.getMessage());
        }
    }

    /**
     * Helper to build a fields map cleanly.
     * Usage: Logger.fields("userId", "john", "boardId", "abc")
     */
    public static Map<String, Object> fields(Object... keyValues) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keyValues.length - 1; i += 2) {
            map.put(keyValues[i].toString(), keyValues[i + 1]);
        }
        return map;
    }


}
