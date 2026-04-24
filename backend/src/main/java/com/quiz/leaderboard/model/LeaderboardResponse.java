package com.quiz.leaderboard.model;

import jakarta.validation.constraints.NotNull;

import java.util.ArrayList;
import java.util.List;

public class LeaderboardResponse {

    @NotNull
    private List<LeaderboardEntry> leaderboard = new ArrayList<>();

    private int totalScore;

    public LeaderboardResponse() {
    }

    public LeaderboardResponse(List<LeaderboardEntry> leaderboard, int totalScore) {
        this.leaderboard = leaderboard;
        this.totalScore = totalScore;
    }

    public List<LeaderboardEntry> getLeaderboard() {
        return leaderboard;
    }

    public void setLeaderboard(List<LeaderboardEntry> leaderboard) {
        this.leaderboard = leaderboard;
    }

    public int getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(int totalScore) {
        this.totalScore = totalScore;
    }
}
