package com.quizlive.authoring.service;

import com.quizlive.authoring.dto.AuthoringDtos.*;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class QuizValidatorService {

    private static final Set<String> SUPPORTED_TYPES = Set.of("MCQ", "TRUE_FALSE", "TEXT_ANSWER", "POLL");

    public ValidationResultDTO validateQuestions(List<QuestionRequest> questions) {
        List<ValidationIssue> errors = new ArrayList<>();
        List<ValidationIssue> warnings = new ArrayList<>();

        if (questions == null || questions.isEmpty()) {
            errors.add(new ValidationIssue(-1, "questions", "Quiz must contain at least one question."));
            return ValidationResultDTO.builder()
                    .valid(false)
                    .totalQuestions(0)
                    .errors(errors)
                    .warnings(warnings)
                    .build();
        }

        for (int i = 0; i < questions.size(); i++) {
            QuestionRequest q = questions.get(i);
            String type = q.getType() != null ? q.getType().trim().toUpperCase() : "";

            if (!SUPPORTED_TYPES.contains(type)) {
                errors.add(new ValidationIssue(i, "type",
                        "Unsupported question type '" + q.getType() + "'. Must be MCQ, TRUE_FALSE, TEXT_ANSWER, or POLL."));
                continue;
            }

            if (q.getText() == null || q.getText().trim().length() < 3) {
                errors.add(new ValidationIssue(i, "text", "Question text must be at least 3 characters."));
            }

            int timeLimit = q.getTimeLimitSeconds() != null ? q.getTimeLimitSeconds() : 20;
            if (timeLimit < 5 || timeLimit > 300) {
                errors.add(new ValidationIssue(i, "timeLimitSeconds", "Time limit must be between 5 and 300 seconds."));
            }

            int points = q.getPoints() != null ? q.getPoints() : 100;
            if (points < 0 || points > 5000) {
                errors.add(new ValidationIssue(i, "points", "Points must be between 0 and 5000."));
            }

            List<OptionRequest> nonEmptyOptions = q.getOptions() == null ? List.of() :
                    q.getOptions().stream()
                            .filter(o -> o.getText() != null && !o.getText().trim().isEmpty())
                            .toList();

            switch (type) {
                case "MCQ" -> {
                    if (nonEmptyOptions.size() < 2 || nonEmptyOptions.size() > 6) {
                        errors.add(new ValidationIssue(i, "options", "MCQ must have between 2 and 6 non-empty options."));
                    }
                    long correctCount = nonEmptyOptions.stream().filter(o -> Boolean.TRUE.equals(o.getIsCorrect())).count();
                    if (correctCount < 1) {
                        errors.add(new ValidationIssue(i, "options", "MCQ must mark at least one option as correct."));
                    }
                    if (hasDuplicateOptions(nonEmptyOptions)) {
                        warnings.add(new ValidationIssue(i, "options", "MCQ contains duplicate option text."));
                    }
                }
                case "TRUE_FALSE" -> {
                    if (nonEmptyOptions.size() != 2) {
                        errors.add(new ValidationIssue(i, "options", "True/False question must have exactly 2 options."));
                    }
                    long correctCount = nonEmptyOptions.stream().filter(o -> Boolean.TRUE.equals(o.getIsCorrect())).count();
                    if (correctCount != 1) {
                        errors.add(new ValidationIssue(i, "options", "True/False question must mark exactly 1 correct option."));
                    }
                }
                case "TEXT_ANSWER" -> {
                    List<String> accepted = parseAcceptedAnswers(q.getAcceptedAnswers());
                    if (accepted.isEmpty()) {
                        errors.add(new ValidationIssue(i, "acceptedAnswers",
                                "Text Answer question must define at least one accepted answer (use '|' to separate alternatives)."));
                    }
                }
                case "POLL" -> {
                    if (nonEmptyOptions.size() < 2 || nonEmptyOptions.size() > 6) {
                        errors.add(new ValidationIssue(i, "options", "Poll must have between 2 and 6 non-empty options."));
                    }
                    if (points > 0) {
                        warnings.add(new ValidationIssue(i, "points", "Poll questions are ungraded; points will not be awarded."));
                    }
                }
            }
        }

        return ValidationResultDTO.builder()
                .valid(errors.isEmpty())
                .totalQuestions(questions.size())
                .errors(errors)
                .warnings(warnings)
                .build();
    }

    public ValidationResultDTO validateDraftDtos(List<QuestionDTO> drafts) {
        List<QuestionRequest> requests = drafts.stream().map(d -> {
            QuestionRequest r = new QuestionRequest();
            r.setType(d.getType());
            r.setText(d.getText());
            r.setAcceptedAnswers(d.getAcceptedAnswers());
            r.setExplanation(d.getExplanation());
            r.setTimeLimitSeconds(d.getTimeLimitSeconds());
            r.setPoints(d.getPoints());
            r.setSpeedBonusEnabled(d.getSpeedBonusEnabled());
            r.setOrderIndex(d.getOrderIndex());
            if (d.getOptions() != null) {
                r.setOptions(d.getOptions().stream().map(o -> {
                    OptionRequest or = new OptionRequest();
                    or.setText(o.getText());
                    or.setIsCorrect(o.getIsCorrect());
                    or.setOrderIndex(o.getOrderIndex());
                    return or;
                }).toList());
            }
            return r;
        }).toList();
        return validateQuestions(requests);
    }

    private boolean hasDuplicateOptions(List<OptionRequest> options) {
        Set<String> seen = new HashSet<>();
        for (OptionRequest o : options) {
            if (!seen.add(o.getText().trim().toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    public static List<String> parseAcceptedAnswers(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split("\\|"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
