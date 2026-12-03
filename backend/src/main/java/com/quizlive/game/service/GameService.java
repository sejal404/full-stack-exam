package com.quizlive.game.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.quizlive.authoring.dto.AuthoringDtos.QuestionRequest;
import com.quizlive.authoring.dto.AuthoringDtos.OptionRequest;
import com.quizlive.authoring.dto.AuthoringDtos.ValidationResultDTO;
import com.quizlive.authoring.entity.Question;
import com.quizlive.authoring.entity.Quiz;
import com.quizlive.authoring.repository.QuizRepository;
import com.quizlive.authoring.service.QuizValidatorService;
import com.quizlive.core.entity.User;
import com.quizlive.core.exception.ApiException;
import com.quizlive.core.repository.UserRepository;
import com.quizlive.core.security.JwtUtil;
import com.quizlive.game.dto.GameDtos.*;
import com.quizlive.game.entity.Answer;
import com.quizlive.game.entity.GameSession;
import com.quizlive.game.entity.Participant;
import com.quizlive.game.model.GamePhase;
import com.quizlive.game.repository.AnswerRepository;
import com.quizlive.game.repository.GameSessionRepository;
import com.quizlive.game.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class GameService {

    private static final long REVEAL_DURATION_MS = 5000L;
    private static final long LEADERBOARD_DURATION_MS = 4000L;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GameSessionRepository gameSessionRepository;
    private final QuizRepository quizRepository;
    private final UserRepository userRepository;
    private final ParticipantRepository participantRepository;
    private final AnswerRepository answerRepository;
    private final QuizValidatorService validatorService;
    private final GameSchedulerService schedulerService;
    private final ScoringService scoringService;
    private final SimpMessagingTemplate messagingTemplate;
    private final TransactionTemplate transactionTemplate;
    private final JwtUtil jwtUtil;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Transactional
    public GameStateSnapshot createGame(CreateGameRequest request, UUID hostId, boolean isAdmin) {
        if (request.getQuizId() == null) {
            throw ApiException.badRequest("quizId is required");
        }
        Quiz quiz = quizRepository.findById(request.getQuizId())
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (Boolean.TRUE.equals(quiz.getDeleted())) {
            throw ApiException.badRequest("Cannot host a deleted quiz");
        }
        if (!isAdmin && !quiz.getHost().getId().equals(hostId)) {
            throw ApiException.forbidden("Not authorized to host this quiz");
        }

        // Validate questions before hosting
        ValidationResultDTO validation = validatorService.validateQuestions(toQuestionRequests(quiz.getQuestions()));
        if (!validation.isValid()) {
            throw ApiException.badRequest("Quiz must pass validation before starting a live game: "
                    + validation.getErrors().get(0).getMessage());
        }
        if (!Boolean.TRUE.equals(quiz.getValidated())) {
            quiz.setValidated(true);
            quizRepository.save(quiz);
        }

        User host = userRepository.findById(hostId)
                .orElseThrow(() -> ApiException.notFound("Host not found"));

        GameSession game = GameSession.builder()
                .quiz(quiz)
                .host(host)
                .pin(generateUniquePin())
                .phase(GamePhase.LOBBY)
                .currentQuestionIndex(0)
                .autoAdvance(!Boolean.FALSE.equals(request.getAutoAdvance()))
                .build();

        game = gameSessionRepository.save(game);
        return buildSnapshot(game, null, true);
    }

    public GameStateSnapshot startGame(UUID gameId, UUID hostId, boolean isAdmin) {
        GameStateSnapshot snapshot = transactionTemplate.execute(status -> {
            GameSession game = requireHostGame(gameId, hostId, isAdmin);
            if (game.getPhase() != GamePhase.LOBBY) {
                throw ApiException.badRequest("Game has already started");
            }
            if (game.getQuiz().getQuestions().isEmpty()) {
                throw ApiException.badRequest("Quiz has no questions");
            }
            game.setStartedAt(LocalDateTime.now());
            activateQuestion(game, 0);
            gameSessionRepository.save(game);
            return buildSnapshot(game, null, false);
        });
        broadcastState(snapshot);
        scheduleQuestionDeadline(snapshot.getGameId(), 0, snapshot.getPhaseDeadlineMs());
        return snapshot;
    }

    public GameStateSnapshot revealNow(UUID gameId, UUID hostId, boolean isAdmin) {
        GameStateSnapshot snapshot = transactionTemplate.execute(status -> {
            GameSession game = requireHostGame(gameId, hostId, isAdmin);
            if (game.getPhase() != GamePhase.QUESTION_ACTIVE) {
                throw ApiException.badRequest("Can only reveal when a question is active");
            }
            schedulerService.cancel(gameId);
            transitionToReveal(game);
            gameSessionRepository.save(game);
            return buildSnapshot(game, null, true);
        });
        broadcastState(snapshot);
        if (snapshot.isAutoAdvance() && snapshot.getPhaseDeadlineMs() != null) {
            scheduleRevealDeadline(gameId, snapshot.getCurrentQuestionIndex(), snapshot.getPhaseDeadlineMs());
        }
        return snapshot;
    }

    public GameStateSnapshot nextStep(UUID gameId, UUID hostId, boolean isAdmin) {
        GameStateSnapshot snapshot = transactionTemplate.execute(status -> {
            GameSession game = requireHostGame(gameId, hostId, isAdmin);
            schedulerService.cancel(gameId);

            if (game.getPhase() == GamePhase.LOBBY) {
                game.setStartedAt(LocalDateTime.now());
                activateQuestion(game, 0);
            } else if (game.getPhase() == GamePhase.QUESTION_ACTIVE) {
                transitionToReveal(game);
            } else if (game.getPhase() == GamePhase.QUESTION_REVEAL) {
                int nextIdx = game.getCurrentQuestionIndex() + 1;
                if (nextIdx >= game.getQuiz().getQuestions().size()) {
                    finishGame(game);
                } else {
                    transitionToLeaderboard(game);
                }
            } else if (game.getPhase() == GamePhase.LEADERBOARD) {
                int nextIdx = game.getCurrentQuestionIndex() + 1;
                if (nextIdx >= game.getQuiz().getQuestions().size()) {
                    finishGame(game);
                } else {
                    activateQuestion(game, nextIdx);
                }
            }
            gameSessionRepository.save(game);
            return buildSnapshot(game, null, true);
        });

        broadcastState(snapshot);
        scheduleCurrentPhaseIfNeeded(snapshot);
        return snapshot;
    }

    public GameStateSnapshot endGame(UUID gameId, UUID actorId, boolean isAdmin) {
        schedulerService.cancel(gameId);
        GameStateSnapshot snapshot = transactionTemplate.execute(status -> {
            GameSession game = requireHostGame(gameId, actorId, isAdmin);
            finishGame(game);
            gameSessionRepository.save(game);
            return buildSnapshot(game, null, true);
        });
        broadcastState(snapshot);
        return snapshot;
    }

    @Transactional
    public GameStateSnapshot setAutoAdvance(UUID gameId, boolean autoAdvance, UUID hostId, boolean isAdmin) {
        GameSession game = requireHostGame(gameId, hostId, isAdmin);
        game.setAutoAdvance(autoAdvance);
        gameSessionRepository.save(game);
        GameStateSnapshot snapshot = buildSnapshot(game, null, true);
        broadcastState(snapshot);
        return snapshot;
    }

    public JoinGameResponse joinByPin(String pin, JoinGameRequest request, User authenticatedUser) {
        String normalizedPin = pin.trim().toUpperCase();
        String cleanName = request.getDisplayName() != null ? request.getDisplayName().trim() : "";
        if (cleanName.isEmpty() && (request.getReconnectToken() == null || request.getReconnectToken().isBlank())) {
            throw ApiException.badRequest("Display name is required");
        }

        JoinGameResponse response = transactionTemplate.execute(status -> {
            GameSession game = gameSessionRepository.findByPin(normalizedPin)
                    .orElseThrow(() -> ApiException.notFound("No live game found with PIN: " + normalizedPin));

            if (game.getPhase() == GamePhase.ENDED) {
                throw ApiException.badRequest("This game has already ended");
            }

            // Reconnect if matching reconnectToken exists for this game
            if (request.getReconnectToken() != null && !request.getReconnectToken().isBlank()) {
                Optional<Participant> existing = participantRepository.findByReconnectToken(request.getReconnectToken());
                if (existing.isPresent() && existing.get().getGameSession().getId().equals(game.getId())) {
                    Participant p = existing.get();
                    p.setConnected(true);
                    p.setLastSeenAt(LocalDateTime.now());
                    participantRepository.save(p);
                    String guestToken = jwtUtil.generateGuestToken(p.getId(), game.getId());
                    GameStateSnapshot snap = buildSnapshot(game, p.getId(), false);
                    return JoinGameResponse.builder()
                            .gameId(game.getId())
                            .pin(game.getPin())
                            .participantId(p.getId())
                            .reconnectToken(p.getReconnectToken())
                            .guestToken(guestToken)
                            .displayName(p.getDisplayName())
                            .avatarEmoji(p.getAvatarEmoji())
                            .restored(true)
                            .state(snap)
                            .build();
                }
            }

            Participant participant = Participant.builder()
                    .gameSession(game)
                    .user(authenticatedUser)
                    .displayName(cleanName)
                    .avatarEmoji(request.getAvatarEmoji() != null && !request.getAvatarEmoji().isBlank()
                            ? request.getAvatarEmoji() : "🎓")
                    .reconnectToken(UUID.randomUUID().toString().replace("-", ""))
                    .score(0)
                    .streak(0)
                    .connected(true)
                    .lastSeenAt(LocalDateTime.now())
                    .build();

            participant = participantRepository.save(participant);
            scoringService.updateRanks(game.getId());

            String guestToken = jwtUtil.generateGuestToken(participant.getId(), game.getId());
            GameStateSnapshot snap = buildSnapshot(game, participant.getId(), false);

            return JoinGameResponse.builder()
                    .gameId(game.getId())
                    .pin(game.getPin())
                    .participantId(participant.getId())
                    .reconnectToken(participant.getReconnectToken())
                    .guestToken(guestToken)
                    .displayName(participant.getDisplayName())
                    .avatarEmoji(participant.getAvatarEmoji())
                    .restored(false)
                    .state(snap)
                    .build();
        });

        broadcastParticipantUpdate(response.getGameId(), response.getPin(), response.isRestored() ? "RECONNECTED" : "JOINED", response);
        broadcastState(response.getState());
        return response;
    }

    public GameStateSnapshot reconnect(String pin, ReconnectRequest request) {
        String normalizedPin = pin.trim().toUpperCase();
        GameStateSnapshot snapshot = transactionTemplate.execute(status -> {
            GameSession game = gameSessionRepository.findByPin(normalizedPin)
                    .orElseThrow(() -> ApiException.notFound("Game not found"));

            Participant participant = null;
            if (request.getReconnectToken() != null && !request.getReconnectToken().isBlank()) {
                participant = participantRepository.findByReconnectToken(request.getReconnectToken()).orElse(null);
            }
            if (participant == null && request.getParticipantId() != null) {
                participant = participantRepository.findByIdAndGameSessionId(request.getParticipantId(), game.getId())
                        .orElse(null);
            }
            if (participant == null || !participant.getGameSession().getId().equals(game.getId())) {
                throw ApiException.notFound("Saved session could not be restored for this game");
            }

            participant.setConnected(true);
            participant.setLastSeenAt(LocalDateTime.now());
            participantRepository.save(participant);

            return buildSnapshot(game, participant.getId(), false);
        });

        broadcastState(snapshot);
        return snapshot;
    }

    @Transactional(readOnly = true)
    public GameStateSnapshot getStateById(UUID gameId, UUID participantId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> ApiException.notFound("Game not found"));
        return buildSnapshot(game, participantId, false);
    }

    @Transactional(readOnly = true)
    public GameStateSnapshot getStateByPin(String pin, UUID participantId) {
        GameSession game = gameSessionRepository.findByPin(pin.trim().toUpperCase())
                .orElseThrow(() -> ApiException.notFound("Game not found for PIN: " + pin));
        return buildSnapshot(game, participantId, false);
    }

    @Transactional(readOnly = true)
    public List<GameSummaryItem> getHostGames(UUID hostId) {
        return gameSessionRepository.findByHostIdOrderByCreatedAtDesc(hostId).stream()
                .map(g -> GameSummaryItem.builder()
                        .gameId(g.getId())
                        .pin(g.getPin())
                        .quizId(g.getQuiz().getId())
                        .quizTitle(g.getQuiz().getTitle())
                        .phase(g.getPhase())
                        .participantCount((int) participantRepository.countByGameSessionId(g.getId()))
                        .totalQuestions(g.getQuiz().getQuestions().size())
                        .createdAt(g.getCreatedAt())
                        .startedAt(g.getStartedAt())
                        .endedAt(g.getEndedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMyHistory(UUID userId) {
        List<Participant> entries = participantRepository.findByUserIdOrderByJoinedAtDesc(userId);
        List<Map<String, Object>> history = new ArrayList<>();
        for (Participant p : entries) {
            GameSession g = p.getGameSession();
            long total = participantRepository.countByGameSessionId(g.getId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("gameId", g.getId());
            item.put("pin", g.getPin());
            item.put("quizTitle", g.getQuiz().getTitle());
            item.put("phase", g.getPhase().name());
            item.put("score", p.getScore());
            item.put("rank", p.getRank() != null ? p.getRank() : 1);
            item.put("totalParticipants", total);
            item.put("joinedAt", p.getJoinedAt());
            history.add(item);
        }
        return history;
    }

    public byte[] generateQrCode(String pin) throws Exception {
        String normalizedPin = pin.trim().toUpperCase();
        String url = frontendUrl.replaceAll("/+$", "") + "/join/" + normalizedPin;
        QRCodeWriter writer = new QRCodeWriter();
        var bitMatrix = writer.encode(url, BarcodeFormat.QR_CODE, 320, 320);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(bitMatrix, "PNG", out);
        return out.toByteArray();
    }

    public AnswerAck handleAnswerSubmission(UUID gameId, AnswerSubmissionRequest request) {
        AnswerAck ack = scoringService.recordAnswer(gameId, request);

        if (ack.isAccepted()) {
            // Send private ack to the player
            messagingTemplate.convertAndSend(
                    "/topic/games/" + gameId + "/participant/" + request.getParticipantId(),
                    ack
            );

            // Check if all participants have answered; if so, reveal immediately!
            GameStateSnapshot updated = transactionTemplate.execute(status -> {
                GameSession game = gameSessionRepository.findById(gameId).orElse(null);
                if (game == null || game.getPhase() != GamePhase.QUESTION_ACTIVE) return null;

                Question activeQ = game.getQuiz().getQuestions().get(game.getCurrentQuestionIndex());
                long totalPlayers = participantRepository.countByGameSessionId(gameId);
                long answered = answerRepository.countByGameSessionIdAndQuestionId(gameId, activeQ.getId());

                if (totalPlayers > 0 && answered >= totalPlayers) {
                    schedulerService.cancel(gameId);
                    transitionToReveal(game);
                    gameSessionRepository.save(game);
                    return buildSnapshot(game, null, true);
                }
                return buildSnapshot(game, null, false);
            });

            if (updated != null) {
                broadcastState(updated);
                if (updated.getPhase() == GamePhase.QUESTION_REVEAL && updated.isAutoAdvance() && updated.getPhaseDeadlineMs() != null) {
                    scheduleRevealDeadline(gameId, updated.getCurrentQuestionIndex(), updated.getPhaseDeadlineMs());
                }
            }
        } else if (request.getParticipantId() != null) {
            messagingTemplate.convertAndSend(
                    "/topic/games/" + gameId + "/participant/" + request.getParticipantId(),
                    ack
            );
        }

        return ack;
    }

    // ---- Server TaskScheduler Deadline Callbacks ----

    private void scheduleCurrentPhaseIfNeeded(GameStateSnapshot snapshot) {
        if (snapshot.getPhaseDeadlineMs() == null) return;
        switch (snapshot.getPhase()) {
            case QUESTION_ACTIVE -> scheduleQuestionDeadline(
                    snapshot.getGameId(), snapshot.getCurrentQuestionIndex(), snapshot.getPhaseDeadlineMs());
            case QUESTION_REVEAL -> scheduleRevealDeadline(
                    snapshot.getGameId(), snapshot.getCurrentQuestionIndex(), snapshot.getPhaseDeadlineMs());
            case LEADERBOARD -> scheduleLeaderboardDeadline(
                    snapshot.getGameId(), snapshot.getCurrentQuestionIndex(), snapshot.getPhaseDeadlineMs());
            default -> { }
        }
    }

    private void scheduleQuestionDeadline(UUID gameId, int expectedQuestionIdx, Long deadlineMs) {
        if (deadlineMs == null) return;
        schedulerService.scheduleAt(gameId, deadlineMs, () -> {
            GameStateSnapshot next = transactionTemplate.execute(status -> {
                GameSession game = gameSessionRepository.findById(gameId).orElse(null);
                if (game == null || game.getPhase() != GamePhase.QUESTION_ACTIVE
                        || game.getCurrentQuestionIndex() != expectedQuestionIdx) {
                    return null;
                }
                transitionToReveal(game);
                gameSessionRepository.save(game);
                return buildSnapshot(game, null, true);
            });
            if (next != null) {
                broadcastState(next);
                if (next.isAutoAdvance() && next.getPhaseDeadlineMs() != null) {
                    scheduleRevealDeadline(gameId, expectedQuestionIdx, next.getPhaseDeadlineMs());
                }
            }
        });
    }

    private void scheduleRevealDeadline(UUID gameId, int expectedQuestionIdx, Long deadlineMs) {
        if (deadlineMs == null) return;
        schedulerService.scheduleAt(gameId, deadlineMs, () -> {
            GameStateSnapshot next = transactionTemplate.execute(status -> {
                GameSession game = gameSessionRepository.findById(gameId).orElse(null);
                if (game == null || game.getPhase() != GamePhase.QUESTION_REVEAL
                        || game.getCurrentQuestionIndex() != expectedQuestionIdx) {
                    return null;
                }
                int nextIdx = game.getCurrentQuestionIndex() + 1;
                if (nextIdx >= game.getQuiz().getQuestions().size()) {
                    finishGame(game);
                } else {
                    transitionToLeaderboard(game);
                }
                gameSessionRepository.save(game);
                return buildSnapshot(game, null, true);
            });
            if (next != null) {
                broadcastState(next);
                if (next.getPhase() == GamePhase.LEADERBOARD && next.isAutoAdvance() && next.getPhaseDeadlineMs() != null) {
                    scheduleLeaderboardDeadline(gameId, expectedQuestionIdx, next.getPhaseDeadlineMs());
                }
            }
        });
    }

    private void scheduleLeaderboardDeadline(UUID gameId, int expectedQuestionIdx, Long deadlineMs) {
        if (deadlineMs == null) return;
        schedulerService.scheduleAt(gameId, deadlineMs, () -> {
            GameStateSnapshot next = transactionTemplate.execute(status -> {
                GameSession game = gameSessionRepository.findById(gameId).orElse(null);
                if (game == null || game.getPhase() != GamePhase.LEADERBOARD
                        || game.getCurrentQuestionIndex() != expectedQuestionIdx) {
                    return null;
                }
                int nextIdx = game.getCurrentQuestionIndex() + 1;
                if (nextIdx >= game.getQuiz().getQuestions().size()) {
                    finishGame(game);
                } else {
                    activateQuestion(game, nextIdx);
                }
                gameSessionRepository.save(game);
                return buildSnapshot(game, null, false);
            });
            if (next != null) {
                broadcastState(next);
                scheduleCurrentPhaseIfNeeded(next);
            }
        });
    }

    // ---- Internal Phase Transitions ----

    private void activateQuestion(GameSession game, int questionIndex) {
        Question q = game.getQuiz().getQuestions().get(questionIndex);
        long now = System.currentTimeMillis();
        long durationMs = (q.getTimeLimitSeconds() != null ? q.getTimeLimitSeconds() : 20) * 1000L;
        game.setPhase(GamePhase.QUESTION_ACTIVE);
        game.setCurrentQuestionIndex(questionIndex);
        game.setPhaseStartedAtMs(now);
        game.setPhaseDeadlineMs(now + durationMs);
    }

    private void transitionToReveal(GameSession game) {
        long now = System.currentTimeMillis();
        game.setPhase(GamePhase.QUESTION_REVEAL);
        game.setPhaseStartedAtMs(now);
        game.setPhaseDeadlineMs(Boolean.TRUE.equals(game.getAutoAdvance()) ? now + REVEAL_DURATION_MS : null);
        scoringService.updateRanks(game.getId());
    }

    private void transitionToLeaderboard(GameSession game) {
        long now = System.currentTimeMillis();
        game.setPhase(GamePhase.LEADERBOARD);
        game.setPhaseStartedAtMs(now);
        game.setPhaseDeadlineMs(Boolean.TRUE.equals(game.getAutoAdvance()) ? now + LEADERBOARD_DURATION_MS : null);
        scoringService.updateRanks(game.getId());
    }

    private void finishGame(GameSession game) {
        long now = System.currentTimeMillis();
        game.setPhase(GamePhase.ENDED);
        game.setPhaseStartedAtMs(now);
        game.setPhaseDeadlineMs(null);
        if (game.getEndedAt() == null) {
            game.setEndedAt(LocalDateTime.now());
        }
        scoringService.updateRanks(game.getId());
    }

    // ---- Snapshot & Broadcast Helpers ----

    private void broadcastState(GameStateSnapshot snapshot) {
        messagingTemplate.convertAndSend("/topic/games/" + snapshot.getGameId() + "/state", snapshot);
        messagingTemplate.convertAndSend("/topic/games/pin/" + snapshot.getPin() + "/state", snapshot);
    }

    private void broadcastParticipantUpdate(UUID gameId, String pin, String eventType, JoinGameResponse payload) {
        Map<String, Object> event = Map.of(
                "type", eventType,
                "participantId", payload.getParticipantId(),
                "displayName", payload.getDisplayName(),
                "avatarEmoji", payload.getAvatarEmoji()
        );
        messagingTemplate.convertAndSend("/topic/games/" + gameId + "/participants", event);
        messagingTemplate.convertAndSend("/topic/games/pin/" + pin + "/participants", event);
    }

    private GameStateSnapshot buildSnapshot(GameSession game, UUID participantId, boolean revealAnswerKey) {
        Quiz quiz = game.getQuiz();
        List<Question> questions = quiz.getQuestions();
        questions.size();
        questions.forEach(q -> q.getOptions().size());

        boolean shouldRevealKey = revealAnswerKey
                || game.getPhase() == GamePhase.QUESTION_REVEAL
                || game.getPhase() == GamePhase.LEADERBOARD
                || game.getPhase() == GamePhase.ENDED;

        Question activeQ = (!questions.isEmpty() && game.getCurrentQuestionIndex() < questions.size())
                ? questions.get(game.getCurrentQuestionIndex())
                : null;

        List<Answer> currentAnswers = activeQ != null
                ? answerRepository.findByGameSessionIdAndQuestionId(game.getId(), activeQ.getId())
                : List.of();
        Set<UUID> answeredParticipantIds = currentAnswers.stream()
                .map(a -> a.getParticipant().getId())
                .collect(Collectors.toSet());

        List<Participant> participants = participantRepository.findByGameSessionIdOrderByScoreDescJoinedAtAsc(game.getId());

        List<ParticipantView> leaderboard = new ArrayList<>();
        for (int i = 0; i < participants.size(); i++) {
            Participant p = participants.get(i);
            leaderboard.add(ParticipantView.builder()
                    .id(p.getId())
                    .displayName(p.getDisplayName())
                    .avatarEmoji(p.getAvatarEmoji())
                    .score(p.getScore())
                    .streak(p.getStreak())
                    .rank(p.getRank() != null ? p.getRank() : i + 1)
                    .connected(Boolean.TRUE.equals(p.getConnected()))
                    .answeredCurrent(answeredParticipantIds.contains(p.getId()))
                    .build());
        }

        QuestionView qView = null;
        AnswerDistributionView distView = null;
        MyAnswerView myAnswerView = null;

        if (activeQ != null && game.getPhase() != GamePhase.LOBBY) {
            qView = QuestionView.builder()
                    .id(activeQ.getId())
                    .type(activeQ.getType())
                    .text(activeQ.getText())
                    .timeLimitSeconds(activeQ.getTimeLimitSeconds())
                    .points(activeQ.getPoints())
                    .questionIndex(game.getCurrentQuestionIndex())
                    .totalQuestions(questions.size())
                    .acceptedAnswers(shouldRevealKey ? activeQ.getAcceptedAnswers() : null)
                    .explanation(shouldRevealKey ? activeQ.getExplanation() : null)
                    .options(activeQ.getOptions().stream().map(o -> OptionView.builder()
                            .id(o.getId())
                            .text(o.getText())
                            .orderIndex(o.getOrderIndex())
                            .isCorrect(shouldRevealKey ? o.getIsCorrect() : null)
                            .build()).toList())
                    .build();

            Map<String, Integer> optionCounts = new LinkedHashMap<>();
            activeQ.getOptions().forEach(o -> optionCounts.put(o.getId().toString(), 0));
            List<String> textAnswers = new ArrayList<>();
            for (Answer ans : currentAnswers) {
                if (ans.getOptionId() != null) {
                    optionCounts.merge(ans.getOptionId().toString(), 1, Integer::sum);
                }
                if (ans.getTextAnswer() != null && !ans.getTextAnswer().isBlank()) {
                    textAnswers.add(ans.getTextAnswer());
                }
            }
            distView = AnswerDistributionView.builder()
                    .totalAnswered(currentAnswers.size())
                    .totalParticipants(participants.size())
                    .optionCounts(optionCounts)
                    .recentTextAnswers(textAnswers)
                    .build();

            if (participantId != null) {
                myAnswerView = answerRepository
                        .findByGameSessionIdAndParticipantIdAndQuestionId(game.getId(), participantId, activeQ.getId())
                        .map(a -> MyAnswerView.builder()
                                .questionId(activeQ.getId())
                                .optionId(a.getOptionId())
                                .textAnswer(a.getTextAnswer())
                                .isCorrect(shouldRevealKey ? a.getIsCorrect() : null)
                                .pointsEarned(shouldRevealKey ? a.getPointsEarned() : 0)
                                .responseTimeMs(a.getResponseTimeMs())
                                .build())
                        .orElse(null);
            }
        }

        return GameStateSnapshot.builder()
                .gameId(game.getId())
                .pin(game.getPin())
                .quizId(quiz.getId())
                .quizTitle(quiz.getTitle())
                .phase(game.getPhase())
                .currentQuestionIndex(game.getCurrentQuestionIndex())
                .totalQuestions(questions.size())
                .serverTimeMs(System.currentTimeMillis())
                .phaseStartedAtMs(game.getPhaseStartedAtMs())
                .phaseDeadlineMs(game.getPhaseDeadlineMs())
                .autoAdvance(Boolean.TRUE.equals(game.getAutoAdvance()))
                .currentQuestion(qView)
                .distribution(distView)
                .leaderboard(leaderboard)
                .myAnswer(myAnswerView)
                .startedAt(game.getStartedAt())
                .endedAt(game.getEndedAt())
                .build();
    }

    private GameSession requireHostGame(UUID gameId, UUID actorId, boolean isAdmin) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> ApiException.notFound("Game session not found"));
        if (!isAdmin && !game.getHost().getId().equals(actorId)) {
            throw ApiException.forbidden("Not authorized to control this game session");
        }
        return game;
    }

    private String generateUniquePin() {
        for (int attempt = 0; attempt < 25; attempt++) {
            String pin = String.format("%06d", RANDOM.nextInt(1_000_000));
            if (!gameSessionRepository.existsByPin(pin)) {
                return pin;
            }
        }
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    private List<QuestionRequest> toQuestionRequests(List<Question> questions) {
        return questions.stream().map(q -> {
            QuestionRequest qr = new QuestionRequest();
            qr.setType(q.getType());
            qr.setText(q.getText());
            qr.setAcceptedAnswers(q.getAcceptedAnswers());
            qr.setTimeLimitSeconds(q.getTimeLimitSeconds());
            qr.setPoints(q.getPoints());
            qr.setOptions(q.getOptions().stream().map(o -> {
                OptionRequest or = new OptionRequest();
                or.setText(o.getText());
                or.setIsCorrect(o.getIsCorrect());
                return or;
            }).toList());
            return qr;
        }).toList();
    }
}
