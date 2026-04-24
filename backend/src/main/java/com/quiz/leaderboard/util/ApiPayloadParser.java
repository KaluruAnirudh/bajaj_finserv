package com.quiz.leaderboard.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.quiz.leaderboard.model.QuizEvent;

import java.util.ArrayList;
import java.util.List;

public final class ApiPayloadParser {

    private ApiPayloadParser() {
    }

    public static List<QuizEvent> extractEvents(JsonNode payload) {
        List<QuizEvent> events = new ArrayList<>();

        if (payload == null || payload.isNull()) {
            return events;
        }

        JsonNode eventNodes = resolveEventArray(payload);
        if (eventNodes == null || !eventNodes.isArray()) {
            return events;
        }

        for (JsonNode eventNode : eventNodes) {
            String roundId = readText(eventNode, "roundId", "roundID", "round");
            String participant = readText(eventNode, "participant", "player", "name");
            Integer score = readInteger(eventNode, "score", "points", "marks");

            if (roundId == null || participant == null || score == null) {
                continue;
            }

            events.add(new QuizEvent(roundId, participant, score));
        }

        return events;
    }

    private static JsonNode resolveEventArray(JsonNode payload) {
        if (payload.isArray()) {
            return payload;
        }

        if (payload.has("messages")) {
            return payload.get("messages");
        }

        if (payload.has("data")) {
            JsonNode dataNode = payload.get("data");
            if (dataNode.isArray()) {
                return dataNode;
            }
            if (dataNode.has("messages")) {
                return dataNode.get("messages");
            }
        }

        return null;
    }

    private static String readText(JsonNode node, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode valueNode = node.get(fieldName);
            if (valueNode != null && !valueNode.isNull()) {
                String value = valueNode.asText().trim();
                if (!value.isEmpty()) {
                    return value;
                }
            }
        }
        return null;
    }

    private static Integer readInteger(JsonNode node, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode valueNode = node.get(fieldName);
            if (valueNode == null || valueNode.isNull()) {
                continue;
            }

            if (valueNode.isInt() || valueNode.isLong()) {
                return valueNode.asInt();
            }

            String rawValue = valueNode.asText().trim();
            if (rawValue.isEmpty()) {
                continue;
            }

            try {
                return Integer.parseInt(rawValue);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
