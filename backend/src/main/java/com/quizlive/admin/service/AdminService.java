package com.quizlive.admin.service;

import com.quizlive.authoring.entity.Quiz;
import com.quizlive.authoring.repository.QuizRepository;
import com.quizlive.core.entity.User;
import com.quizlive.core.exception.ApiException;
import com.quizlive.core.repository.UserRepository;
import com.quizlive.game.entity.GameSession;
import com.quizlive.game.model.GamePhase;
import com.quizlive.game.repository.GameSessionRepository;
import com.quizlive.game.repository.ParticipantRepository;
import com.quizlive.game.service.GameService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final QuizRepository quizRepository;
    private final GameSessionRepository gameSessionRepository;
    private final ParticipantRepository participantRepository;
    private final GameService gameService;

    @Transactional(readOnly = true)
    public Map<String, Object> getOverview() {
        long totalUsers = userRepository.count();
        long totalQuizzes = quizRepository.countByDeletedFalse();
        long totalGames = gameSessionRepository.count();
        long activeGames = gameSessionRepository.countByPhaseNot(GamePhase.ENDED);

        return Map.of(
                "totalUsers", totalUsers,
                "totalQuizzes", totalQuizzes,
                "totalGames", totalGames,
                "activeGames", activeGames
        );
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listUsers() {
        return userRepository.findAllByOrderByCreatedAtDesc().stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("email", u.getEmail());
            m.put("displayName", u.getDisplayName());
            m.put("role", u.getRole());
            m.put("active", !Boolean.TRUE.equals(u.getDeleted()));
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> updateUserRole(UUID userId, String role) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        String normalized = role.trim().toUpperCase();
        if (!normalized.startsWith("ROLE_")) normalized = "ROLE_" + normalized;
        if (!Set.of("ROLE_HOST", "ROLE_PLAYER", "ROLE_ADMIN").contains(normalized)) {
            throw ApiException.badRequest("Invalid role: " + role);
        }
        user.setRole(normalized);
        userRepository.save(user);
        return Map.of("id", user.getId(), "role", user.getRole());
    }

    @Transactional
    public Map<String, Object> toggleUserStatus(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        user.setDeleted(!Boolean.TRUE.equals(user.getDeleted()));
        userRepository.save(user);
        return Map.of("id", user.getId(), "active", !Boolean.TRUE.equals(user.getDeleted()));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listQuizzes() {
        return quizRepository.findByDeletedFalseOrderByUpdatedAtDesc().stream().map(q -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", q.getId());
            m.put("title", q.getTitle());
            m.put("category", q.getCategory());
            m.put("status", q.getStatus());
            m.put("validated", q.getValidated());
            m.put("questionCount", q.getQuestions().size());
            m.put("hostName", q.getHost() != null ? q.getHost().getDisplayName() : "-");
            m.put("updatedAt", q.getUpdatedAt());
            return m;
        }).toList();
    }

    @Transactional
    public void deleteQuiz(UUID quizId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        quiz.setDeleted(true);
        quizRepository.save(quiz);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listGames() {
        return gameSessionRepository.findAllByOrderByCreatedAtDesc().stream().map(g -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("gameId", g.getId());
            m.put("pin", g.getPin());
            m.put("quizTitle", g.getQuiz().getTitle());
            m.put("hostName", g.getHost().getDisplayName());
            m.put("phase", g.getPhase().name());
            m.put("participantCount", participantRepository.countByGameSessionId(g.getId()));
            m.put("createdAt", g.getCreatedAt());
            return m;
        }).toList();
    }

    public void forceEndGame(UUID gameId, UUID adminId) {
        gameService.endGame(gameId, adminId, true);
    }
}
