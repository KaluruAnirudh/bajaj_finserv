package com.quiz.leaderboard.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AppProperties {

    @Value("${quiz.api.base-url}")
    private String quizApiBaseUrl;

    @Value("${quiz.reg-no:${REG_NO:}}")
    private String registrationNumber;

    public String getQuizApiBaseUrl() {
        return quizApiBaseUrl == null ? null : quizApiBaseUrl.trim();
    }

    public String getRegistrationNumber() {
        return registrationNumber == null ? null : registrationNumber.trim();
    }
}
