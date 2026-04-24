package com.quiz.leaderboard.controller;

import com.quiz.leaderboard.model.LeaderboardResponse;
import com.quiz.leaderboard.service.QuizLeaderboardService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class LeaderboardController {

    private final QuizLeaderboardService quizLeaderboardService;

    public LeaderboardController(QuizLeaderboardService quizLeaderboardService) {
        this.quizLeaderboardService = quizLeaderboardService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> apiHome() {
        return ResponseEntity.ok(Map.of(
                "message", "Quiz Leaderboard API is running.",
                "endpoints", new String[]{"/api/leaderboard", "/api/submit"}
        ));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<LeaderboardResponse> fetchLeaderboard() {
        return ResponseEntity.ok(quizLeaderboardService.fetchLeaderboard());
    }

    @PostMapping("/submit")
    public ResponseEntity<Map<String, Object>> submitLeaderboard(
            @Valid @RequestBody(required = false) LeaderboardResponse leaderboardResponse
    ) {
        return ResponseEntity.ok(quizLeaderboardService.submitLeaderboard(leaderboardResponse));
    }
}
