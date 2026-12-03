package com.quizlive.authoring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class AuthoringDtos {

    @Data
    public static class RegisterRequest {
        @NotBlank(message = "Email is required")
        private String email;
        @NotBlank(message = "Password is required")
        private String password;
        @NotBlank(message = "Display name is required")
        private String displayName;
        private String role = "PLAYER"; // HOST or PLAYER
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "Email is required")
        private String email;
        @NotBlank(message = "Password is required")
        private String password;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AuthResponse {
        private String accessToken;
        private String refreshToken;
        private UserInfo user;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class UserInfo {
        private UUID id;
        private String email;
        private String displayName;
        private String role;
    }

    @Data
    public static class CreateQuizRequest {
        @NotBlank(message = "Title is required")
        private String title;
        private String description;
        private String category;
        private List<QuestionRequest> questions;
    }

    @Data
    public static class QuestionRequest {
        private UUID id;
        @NotBlank(message = "Question type is required")
        private String type; // MCQ, TRUE_FALSE, TEXT_ANSWER, POLL
        @NotBlank(message = "Question text is required")
        private String text;
        private String acceptedAnswers;
        private String explanation;
        private Integer timeLimitSeconds = 20;
        private Integer points = 100;
        private Boolean speedBonusEnabled = true;
        private Integer orderIndex;
        private List<OptionRequest> options;
    }

    @Data
    public static class OptionRequest {
        private UUID id;
        private String text;
        private Boolean isCorrect = false;
        private Integer orderIndex;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class QuizDTO {
        private UUID id;
        private String title;
        private String description;
        private String category;
        private String status;
        private Boolean validated;
        private UUID hostId;
        private String hostName;
        private List<QuestionDTO> questions;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class QuestionDTO {
        private UUID id;
        private String type;
        private String text;
        private String acceptedAnswers;
        private String explanation;
        private Integer timeLimitSeconds;
        private Integer points;
        private Boolean speedBonusEnabled;
        private Integer orderIndex;
        private List<OptionDTO> options;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class OptionDTO {
        private UUID id;
        private String text;
        private Boolean isCorrect;
        private Integer orderIndex;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ValidationIssue {
        private int questionIndex;
        private String field;
        private String message;
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ValidationResultDTO {
        private boolean valid;
        private int totalQuestions;
        private List<ValidationIssue> errors;
        private List<ValidationIssue> warnings;
    }

    @Data
    public static class TopicDraftRequest {
        @NotBlank(message = "Topic is required")
        private String topic;
        private int count = 5;
        private List<String> types; // Optional subset of MCQ, TRUE_FALSE, TEXT_ANSWER, POLL
    }

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class DraftGenerationResponse {
        private String source; // TOPIC, PDF, LLM_OPENAI, LLM_GEMINI
        private String extractedSummary;
        private List<QuestionDTO> drafts;
        private ValidationResultDTO validation;
    }
}
