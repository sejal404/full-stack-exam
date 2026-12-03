package com.quizlive.game.service;

import com.quizlive.authoring.entity.Option;
import com.quizlive.authoring.entity.Question;
import com.quizlive.authoring.service.QuizValidatorService;
import com.quizlive.core.exception.ApiException;
import com.quizlive.game.dto.GameDtos.*;
import com.quizlive.game.entity.Answer;
import com.quizlive.game.entity.GameSession;
import com.quizlive.game.entity.Participant;
import com.quizlive.game.model.GamePhase;
import com.quizlive.game.repository.AnswerRepository;
import com.quizlive.game.repository.GameSessionRepository;
import com.quizlive.game.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ScoringService {

    private final GameSessionRepository gameSessionRepository;
    private final ParticipantRepository participantRepository;
    private final AnswerRepository answerRepository;

    @Transactional
    public AnswerAck recordAnswer(UUID gameId, AnswerSubmissionRequest request) {
        if (request.getParticipantId() == null || request.getQuestionId() == null) {
            throw ApiException.badRequest("participantId and questionId are required");
        }

        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> ApiException.notFound("Game session not found"));

        if (game.getPhase() != GamePhase.QUESTION_ACTIVE) {
            return AnswerAck.builder()
                    .accepted(false)
                    .message("Answers are closed for the current phase (" + game.getPhase() + ").")
                    .questionId(request.getQuestionId())
                    .build();
        }

        long now = System.currentTimeMillis();
        if (game.getPhaseDeadlineMs() != null && now > game.getPhaseDeadlineMs()) {
            return AnswerAck.builder()
                    .accepted(false)
                    .message("Time expired for this question.")
                    .questionId(request.getQuestionId())
                    .build();
        }

        List<Question> questions = game.getQuiz().getQuestions();
        if (game.getCurrentQuestionIndex() >= questions.size()) {
            throw ApiException.badRequest("No active question");
        }
        Question activeQuestion = questions.get(game.getCurrentQuestionIndex());
        if (!activeQuestion.getId().equals(request.getQuestionId())) {
            return AnswerAck.builder()
                    .accepted(false)
                    .message("Submitted question is no longer active.")
                    .questionId(request.getQuestionId())
                    .build();
        }

        Participant participant = participantRepository.findByIdAndGameSessionId(request.getParticipantId(), gameId)
                .orElseThrow(() -> ApiException.notFound("Participant not found in this game"));

        if (answerRepository.existsByGameSessionIdAndParticipantIdAndQuestionId(gameId, participant.getId(), activeQuestion.getId())) {
            return AnswerAck.builder()
                    .accepted(false)
                    .message("Only one answer per player per question is allowed.")
                    .questionId(activeQuestion.getId())
                    .build();
        }

        long startedAtMs = game.getPhaseStartedAtMs() != null ? game.getPhaseStartedAtMs() : now;
        long responseTimeMs = Math.max(0L, now - startedAtMs);

        Boolean isCorrect = null;
        int pointsEarned = 0;
        UUID chosenOptionId = request.getOptionId();
        String chosenText = request.getTextAnswer() != null ? request.getTextAnswer().trim() : null;

        String type = activeQuestion.getType().toUpperCase();
        switch (type) {
            case "MCQ", "TRUE_FALSE" -> {
                if (chosenOptionId == null) {
                    throw ApiException.badRequest("optionId is required for " + type);
                }
                Option selected = activeQuestion.getOptions().stream()
                        .filter(o -> o.getId().equals(chosenOptionId))
                        .findFirst()
                        .orElseThrow(() -> ApiException.badRequest("Invalid optionId for active question"));
                isCorrect = Boolean.TRUE.equals(selected.getIsCorrect());
                pointsEarned = calculatePoints(activeQuestion, isCorrect, responseTimeMs, participant);
            }
            case "TEXT_ANSWER" -> {
                if (chosenText == null || chosenText.isBlank()) {
                    throw ApiException.badRequest("textAnswer is required for TEXT_ANSWER");
                }
                List<String> accepted = QuizValidatorService.parseAcceptedAnswers(activeQuestion.getAcceptedAnswers());
                isCorrect = accepted.stream().anyMatch(a -> a.equalsIgnoreCase(chosenText));
                pointsEarned = calculatePoints(activeQuestion, isCorrect, responseTimeMs, participant);
            }
            case "POLL" -> {
                if (chosenOptionId == null && (chosenText == null || chosenText.isBlank())) {
                    throw ApiException.badRequest("Select a poll option");
                }
                isCorrect = null;
                pointsEarned = 0;
            }
            default -> throw ApiException.badRequest("Unsupported question type: " + type);
        }

        participant.setConnected(true);
        participant.setLastSeenAt(LocalDateTime.now());
        participant.setScore(participant.getScore() + pointsEarned);
        participantRepository.save(participant);

        Answer answer = Answer.builder()
                .gameSession(game)
                .participant(participant)
                .question(activeQuestion)
                .optionId(chosenOptionId)
                .textAnswer(chosenText)
                .isCorrect(isCorrect)
                .pointsEarned(pointsEarned)
                .responseTimeMs(responseTimeMs)
                .build();

        try {
            answerRepository.saveAndFlush(answer);
        } catch (DataIntegrityViolationException ex) {
            return AnswerAck.builder()
                    .accepted(false)
                    .message("Only one answer per player per question is allowed.")
                    .questionId(activeQuestion.getId())
                    .build();
        }

        updateRanks(gameId);

        return AnswerAck.builder()
                .accepted(true)
                .message("Answer locked!")
                .questionId(activeQuestion.getId())
                .optionId(chosenOptionId)
                .textAnswer(chosenText)
                .responseTimeMs(responseTimeMs)
                .build();
    }

    private int calculatePoints(Question question, boolean isCorrect, long responseTimeMs, Participant participant) {
        if (!isCorrect) {
            participant.setStreak(0);
            return 0;
        }
        int basePoints = question.getPoints() != null ? question.getPoints() : 100;
        if (basePoints == 0) {
            participant.setStreak(participant.getStreak() + 1);
            return 0;
        }

        int earned = basePoints;
        if (Boolean.TRUE.equals(question.getSpeedBonusEnabled())) {
            long limitMs = Math.max(1000L, (question.getTimeLimitSeconds() != null ? question.getTimeLimitSeconds() : 20) * 1000L);
            double ratio = Math.min(1.0, (double) responseTimeMs / limitMs);
            // Smooth decay from 100% down to 60%
            earned = (int) Math.round(basePoints * (1.0 - 0.4 * ratio));
        }

        int newStreak = participant.getStreak() + 1;
        participant.setStreak(newStreak);
        if (newStreak >= 3) {
            earned = (int) Math.round(earned * 1.25);
        }
        return earned;
    }

    @Transactional
    public void updateRanks(UUID gameId) {
        List<Participant> sorted = participantRepository.findByGameSessionIdOrderByScoreDescJoinedAtAsc(gameId);
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setRank(i + 1);
        }
        participantRepository.saveAll(sorted);
    }
}
