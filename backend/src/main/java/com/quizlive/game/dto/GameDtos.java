package com.quizlive.game.dto;

import com.quizlive.game.model.GamePhase;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GameDtos {

    @Data
    public static class CreateGameRequest {
        private UUID quizId;
        private Boolean autoAdvance = true;
    }

    @Data
    public static class JoinGameRequest {
        private String displayName;
        private String avatarEmoji;
        private String reconnectToken;
    }

    @Data
    public static class ReconnectRequest {
        private UUID participantId;
        private String reconnectToken;
    }

    @Data
    public static class AnswerSubmissionRequest {
        private UUID participantId;
        private UUID questionId;
        private UUID optionId;
        private String textAnswer;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class JoinGameResponse {
        private UUID gameId;
        private String pin;
        private UUID participantId;
        private String reconnectToken;
        private String guestToken;
        private String displayName;
        private String avatarEmoji;
        private boolean restored;
        private GameStateSnapshot state;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class OptionView {
        private UUID id;
        private String text;
        private Integer orderIndex;
        private Boolean isCorrect; // null while QUESTION_ACTIVE for players
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class QuestionView {
        private UUID id;
        private String type;
        private String text;
        private Integer timeLimitSeconds;
        private Integer points;
        private Integer questionIndex;
        private Integer totalQuestions;
        private List<OptionView> options;
        private String acceptedAnswers; // null while QUESTION_ACTIVE
        private String explanation;     // null while QUESTION_ACTIVE
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ParticipantView {
        private UUID id;
        private String displayName;
        private String avatarEmoji;
        private int score;
        private int streak;
        private Integer rank;
        private boolean connected;
        private boolean answeredCurrent;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class MyAnswerView {
        private UUID questionId;
        private UUID optionId;
        private String textAnswer;
        private Boolean isCorrect; // null during QUESTION_ACTIVE or POLL
        private int pointsEarned;
        private long responseTimeMs;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AnswerDistributionView {
        private int totalAnswered;
        private int totalParticipants;
        private Map<String, Integer> optionCounts;
        private List<String> recentTextAnswers;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class GameStateSnapshot {
        private UUID gameId;
        private String pin;
        private UUID quizId;
        private String quizTitle;
        private GamePhase phase;
        private int currentQuestionIndex;
        private int totalQuestions;
        private long serverTimeMs;
        private Long phaseStartedAtMs;
        private Long phaseDeadlineMs;
        private boolean autoAdvance;
        private QuestionView currentQuestion;
        private AnswerDistributionView distribution;
        private List<ParticipantView> leaderboard;
        private MyAnswerView myAnswer;
        private LocalDateTime startedAt;
        private LocalDateTime endedAt;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class GameSummaryItem {
        private UUID gameId;
        private String pin;
        private UUID quizId;
        private String quizTitle;
        private GamePhase phase;
        private int participantCount;
        private int totalQuestions;
        private LocalDateTime createdAt;
        private LocalDateTime startedAt;
        private LocalDateTime endedAt;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AnswerAck {
        private boolean accepted;
        private String message;
        private UUID questionId;
        private UUID optionId;
        private String textAnswer;
        private long responseTimeMs;
    }
}
