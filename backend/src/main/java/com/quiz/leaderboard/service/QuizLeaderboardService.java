package com.quiz.leaderboard.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.quiz.leaderboard.config.AppProperties;
import com.quiz.leaderboard.model.LeaderboardEntry;
import com.quiz.leaderboard.model.LeaderboardResponse;
import com.quiz.leaderboard.model.QuizEvent;
import com.quiz.leaderboard.util.ApiPayloadParser;
import com.quiz.leaderboard.util.ApiRequestException;
import com.quiz.leaderboard.util.AppException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class QuizLeaderboardService {

    private static final Logger logger = LoggerFactory.getLogger(QuizLeaderboardService.class);
    private static final int POLL_COUNT = 10;
    private static final long POLL_DELAY_MILLIS = 5_000L;

    private final RestTemplate restTemplate;
    private final AppProperties appProperties;

    private volatile LeaderboardResponse latestLeaderboard;

    public QuizLeaderboardService(RestTemplate restTemplate, AppProperties appProperties) {
        this.restTemplate = restTemplate;
        this.appProperties = appProperties;
    }

    public LeaderboardResponse fetchLeaderboard() {
        String regNo = appProperties.getRegistrationNumber();
        if (!StringUtils.hasText(regNo)) {
            throw new AppException("REG_NO is not configured. Set it before fetching the leaderboard.");
        }

        LeaderboardAccumulator accumulator = new LeaderboardAccumulator();

        for (int pollNumber = 0; pollNumber < POLL_COUNT; pollNumber++) {
            logger.info("Polling quiz feed {}/{} for registration number {}", pollNumber + 1, POLL_COUNT, regNo);

            List<QuizEvent> currentPollEvents = fetchPollEvents(regNo, pollNumber);
            logger.info("Poll {} returned {} event(s)", pollNumber, currentPollEvents.size());

            for (QuizEvent event : currentPollEvents) {
                accumulator.record(event);
            }

            if (pollNumber < POLL_COUNT - 1) {
                pauseBetweenPolls(pollNumber);
            }
        }

        List<LeaderboardEntry> sortedEntries = accumulator.buildSortedEntries();
        int totalScore = accumulator.calculateTotalScore(sortedEntries);

        LeaderboardResponse response = new LeaderboardResponse(sortedEntries, totalScore);
        latestLeaderboard = response;

        logger.info(
                "Leaderboard ready. polls={}, rawEvents={}, uniqueEvents={}, duplicatesIgnored={}, participants={}, totalScore={}",
                POLL_COUNT,
                accumulator.getRawEventCount(),
                accumulator.getUniqueEventCount(),
                accumulator.getDuplicatesIgnored(),
                sortedEntries.size(),
                totalScore
        );

        return response;
    }

    public Map<String, Object> submitLeaderboard(LeaderboardResponse requestBody) {
        LeaderboardResponse payload = requestBody;
        if (payload == null || payload.getLeaderboard() == null || payload.getLeaderboard().isEmpty()) {
            payload = latestLeaderboard;
        }

        if (payload == null || payload.getLeaderboard() == null || payload.getLeaderboard().isEmpty()) {
            throw new AppException("No leaderboard data available to submit. Fetch it first.");
        }

        String submitUrl = UriComponentsBuilder
                .fromHttpUrl(appProperties.getQuizApiBaseUrl())
                .path("/quiz/submit")
                .toUriString();

        logger.info("Submitting leaderboard with {} participant(s) and total score {}", payload.getLeaderboard().size(), payload.getTotalScore());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    submitUrl,
                    HttpMethod.POST,
                    new HttpEntity<>(payload, headers),
                    new ParameterizedTypeReference<>() {
                    }
            );

            Map<String, Object> responseBody = response.getBody();
            if (responseBody == null) {
                Map<String, Object> fallbackResponse = new LinkedHashMap<>();
                fallbackResponse.put("message", "Leaderboard submitted successfully.");
                fallbackResponse.put("status", response.getStatusCode().value());
                return fallbackResponse;
            }

            return responseBody;
        } catch (HttpStatusCodeException exception) {
            throw buildApiRequestException(
                    "Failed to submit leaderboard to the validator API.",
                    "The validator API is unavailable right now. Please try submitting again in a little while.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new ApiRequestException(
                    "Failed to submit leaderboard to the validator API.",
                    "The validator API could not be reached. Please try again.",
                    0,
                    exception
            );
        }
    }

    private List<QuizEvent> fetchPollEvents(String regNo, int pollNumber) {
        String messagesUrl = UriComponentsBuilder
                .fromHttpUrl(appProperties.getQuizApiBaseUrl())
                .path("/quiz/messages")
                .queryParam("regNo", regNo)
                .queryParam("poll", pollNumber)
                .toUriString();

        try {
            JsonNode payload = restTemplate.getForObject(messagesUrl, JsonNode.class);
            return ApiPayloadParser.extractEvents(payload);
        } catch (HttpStatusCodeException exception) {
            throw buildApiRequestException(
                    "Failed while polling quiz messages for poll " + pollNumber + ".",
                    "The quiz provider is temporarily unavailable, so the leaderboard could not be fetched right now. Please try again in a minute.",
                    exception
            );
        } catch (RestClientException exception) {
            throw new ApiRequestException(
                    "Failed while polling quiz messages for poll " + pollNumber + ".",
                    "The quiz provider could not be reached, so the leaderboard fetch was stopped.",
                    0,
                    exception
            );
        }
    }

    private void pauseBetweenPolls(int pollNumber) {
        logger.info("Waiting {} seconds before poll {}", POLL_DELAY_MILLIS / 1000, pollNumber + 1);
        try {
            Thread.sleep(POLL_DELAY_MILLIS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AppException("Polling was interrupted before completion.");
        }
    }

    private ApiRequestException buildApiRequestException(String internalMessage, String fallbackUserMessage, HttpStatusCodeException exception) {
        int upstreamStatus = exception.getStatusCode().value();
        String userMessage = fallbackUserMessage;

        if (upstreamStatus >= 500) {
            userMessage = "The quiz provider is temporarily unavailable right now. Our app is running, but the upstream service responded with " + upstreamStatus + ". Please try again shortly.";
        } else if (upstreamStatus == 404) {
            userMessage = "The upstream quiz endpoint was not found. Please verify the provider URL and registration number.";
        } else if (upstreamStatus == 401 || upstreamStatus == 403) {
            userMessage = "The upstream quiz service rejected the request. Please verify the registration number and access permissions.";
        }

        return new ApiRequestException(internalMessage, userMessage, upstreamStatus, exception);
    }

    private static final class LeaderboardAccumulator {

        private final List<QuizEvent> rawEvents = new ArrayList<>();
        private final Set<String> uniqueEventKeys = new HashSet<>();
        private final Map<String, Integer> participantScores = new HashMap<>();
        private int duplicatesIgnored;

        void record(QuizEvent event) {
            rawEvents.add(event);

            String eventKey = event.getRoundId() + "_" + event.getParticipant();
            if (!uniqueEventKeys.add(eventKey)) {
                duplicatesIgnored++;
                logger.info("Ignoring duplicate event key {}", eventKey);
                return;
            }

            participantScores.merge(event.getParticipant(), event.getScore(), Integer::sum);
        }

        List<LeaderboardEntry> buildSortedEntries() {
            return participantScores.entrySet()
                    .stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                            .thenComparing(Map.Entry.comparingByKey()))
                    .map(entry -> new LeaderboardEntry(entry.getKey(), entry.getValue()))
                    .toList();
        }

        int calculateTotalScore(List<LeaderboardEntry> entries) {
            return entries.stream()
                    .mapToInt(LeaderboardEntry::getTotalScore)
                    .sum();
        }

        int getRawEventCount() {
            return rawEvents.size();
        }

        int getUniqueEventCount() {
            return uniqueEventKeys.size();
        }

        int getDuplicatesIgnored() {
            return duplicatesIgnored;
        }
    }
}
