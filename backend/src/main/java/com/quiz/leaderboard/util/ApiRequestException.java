package com.quiz.leaderboard.util;

public class ApiRequestException extends RuntimeException {

    private final int upstreamStatus;
    private final String userMessage;

    public ApiRequestException(String message, String userMessage, int upstreamStatus, Throwable cause) {
        super(message, cause);
        this.userMessage = userMessage;
        this.upstreamStatus = upstreamStatus;
    }

    public int getUpstreamStatus() {
        return upstreamStatus;
    }

    public String getUserMessage() {
        return userMessage;
    }
}
