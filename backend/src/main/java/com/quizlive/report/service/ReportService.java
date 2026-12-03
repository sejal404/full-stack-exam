package com.quizlive.report.service;

import com.quizlive.authoring.entity.Option;
import com.quizlive.authoring.entity.Question;
import com.quizlive.core.exception.ApiException;
import com.quizlive.game.entity.Answer;
import com.quizlive.game.entity.GameSession;
import com.quizlive.game.entity.Participant;
import com.quizlive.game.repository.AnswerRepository;
import com.quizlive.game.repository.GameSessionRepository;
import com.quizlive.game.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final GameSessionRepository gameSessionRepository;
    private final ParticipantRepository participantRepository;
    private final AnswerRepository answerRepository;

    @Transactional(readOnly = true)
    public String getPinForGame(UUID gameId) {
        return gameSessionRepository.findById(gameId)
                .map(GameSession::getPin)
                .orElse(gameId.toString());
    }

    @Transactional(readOnly = true)
    public byte[] generateCsvReport(UUID gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> ApiException.notFound("Game session not found"));

        List<Question> questions = game.getQuiz().getQuestions();
        questions.size();
        questions.forEach(q -> q.getOptions().size());

        List<Participant> participants = participantRepository.findByGameSessionIdOrderByScoreDescJoinedAtAsc(gameId);
        List<Answer> allAnswers = answerRepository.findByGameSessionId(gameId);

        Map<UUID, Map<UUID, Answer>> answersByParticipant = new HashMap<>();
        for (Answer a : allAnswers) {
            answersByParticipant
                    .computeIfAbsent(a.getParticipant().getId(), k -> new HashMap<>())
                    .put(a.getQuestion().getId(), a);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Quiz Title,").append(escapeCsv(game.getQuiz().getTitle())).append("\n");
        sb.append("Game PIN,").append(escapeCsv(game.getPin())).append("\n");
        sb.append("Phase,").append(escapeCsv(game.getPhase().name())).append("\n");
        sb.append("Total Participants,").append(participants.size()).append("\n");
        sb.append("Total Questions,").append(questions.size()).append("\n\n");

        // Header row
        List<String> headers = new ArrayList<>(List.of(
                "Rank", "Display Name", "Total Score", "Streak",
                "Correct Count", "Graded Answered", "Accuracy %", "Avg Response Time (ms)"
        ));
        for (int i = 0; i < questions.size(); i++) {
            headers.add("Q" + (i + 1) + " (" + questions.get(i).getType() + ") Answer");
            headers.add("Q" + (i + 1) + " Points");
        }
        sb.append(headers.stream().map(this::escapeCsv).collect(Collectors.joining(","))).append("\n");

        for (int idx = 0; idx < participants.size(); idx++) {
            Participant p = participants.get(idx);
            Map<UUID, Answer> pAnswers = answersByParticipant.getOrDefault(p.getId(), Map.of());

            long gradedTotal = pAnswers.values().stream().filter(a -> a.getIsCorrect() != null).count();
            long correctCount = pAnswers.values().stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();
            double accuracy = gradedTotal > 0 ? (correctCount * 100.0 / gradedTotal) : 0.0;
            double avgResp = pAnswers.values().stream().mapToLong(Answer::getResponseTimeMs).average().orElse(0.0);

            List<String> row = new ArrayList<>(List.of(
                    String.valueOf(p.getRank() != null ? p.getRank() : idx + 1),
                    p.getDisplayName(),
                    String.valueOf(p.getScore()),
                    String.valueOf(p.getStreak()),
                    String.valueOf(correctCount),
                    String.valueOf(gradedTotal),
                    String.format(Locale.US, "%.1f", accuracy),
                    String.format(Locale.US, "%.0f", avgResp)
            ));

            for (Question q : questions) {
                Answer ans = pAnswers.get(q.getId());
                if (ans == null) {
                    row.add("-");
                    row.add("0");
                } else {
                    String answerDisplay = resolveAnswerText(q, ans);
                    row.add(answerDisplay);
                    row.add(String.valueOf(ans.getPointsEarned()));
                }
            }

            sb.append(row.stream().map(this::escapeCsv).collect(Collectors.joining(","))).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getGameAnalytics(UUID gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> ApiException.notFound("Game session not found"));

        List<Question> questions = game.getQuiz().getQuestions();
        questions.size();
        questions.forEach(q -> q.getOptions().size());

        List<Participant> participants = participantRepository.findByGameSessionIdOrderByScoreDescJoinedAtAsc(gameId);
        List<Answer> answers = answerRepository.findByGameSessionId(gameId);

        double avgScore = participants.stream().mapToInt(Participant::getScore).average().orElse(0.0);
        int maxPossible = questions.stream().mapToInt(q -> q.getPoints() != null ? q.getPoints() : 0).sum();
        double completionRate = (!participants.isEmpty() && !questions.isEmpty())
                ? (answers.size() * 100.0) / (participants.size() * questions.size())
                : 0.0;

        List<Map<String, Object>> questionBreakdown = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            List<Answer> qAnswers = answers.stream()
                    .filter(a -> a.getQuestion().getId().equals(q.getId()))
                    .toList();
            long gradedCount = qAnswers.stream().filter(a -> a.getIsCorrect() != null).count();
            long correctCount = qAnswers.stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();
            double accuracy = gradedCount > 0 ? (correctCount * 100.0 / gradedCount) : 0.0;
            double avgTimeMs = qAnswers.stream().mapToLong(Answer::getResponseTimeMs).average().orElse(0.0);

            Map<String, Object> qb = new LinkedHashMap<>();
            qb.put("questionNumber", i + 1);
            qb.put("questionId", q.getId());
            qb.put("type", q.getType());
            qb.put("text", q.getText());
            qb.put("responses", qAnswers.size());
            qb.put("correctCount", correctCount);
            qb.put("accuracyPercent", Math.round(accuracy * 10.0) / 10.0);
            qb.put("avgResponseTimeMs", Math.round(avgTimeMs));
            questionBreakdown.add(qb);
        }

        List<Map<String, Object>> leaderboard = new ArrayList<>();
        for (int i = 0; i < participants.size(); i++) {
            Participant p = participants.get(i);
            List<Answer> pAns = answers.stream().filter(a -> a.getParticipant().getId().equals(p.getId())).toList();
            long graded = pAns.stream().filter(a -> a.getIsCorrect() != null).count();
            long correct = pAns.stream().filter(a -> Boolean.TRUE.equals(a.getIsCorrect())).count();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("participantId", p.getId());
            row.put("rank", p.getRank() != null ? p.getRank() : i + 1);
            row.put("displayName", p.getDisplayName());
            row.put("avatarEmoji", p.getAvatarEmoji());
            row.put("score", p.getScore());
            row.put("streak", p.getStreak());
            row.put("correctCount", correct);
            row.put("totalAnswered", pAns.size());
            row.put("accuracyPercent", graded > 0 ? Math.round((correct * 1000.0) / graded) / 10.0 : 0.0);
            leaderboard.add(row);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("gameId", game.getId());
        summary.put("pin", game.getPin());
        summary.put("quizTitle", game.getQuiz().getTitle());
        summary.put("phase", game.getPhase().name());
        summary.put("totalParticipants", participants.size());
        summary.put("totalQuestions", questions.size());
        summary.put("maxPossiblePoints", maxPossible);
        summary.put("averageScore", Math.round(avgScore * 10.0) / 10.0);
        summary.put("completionRatePercent", Math.round(completionRate * 10.0) / 10.0);
        summary.put("questionBreakdown", questionBreakdown);
        summary.put("leaderboard", leaderboard);
        return summary;
    }

    private String resolveAnswerText(Question q, Answer ans) {
        if (ans.getTextAnswer() != null && !ans.getTextAnswer().isBlank()) {
            return ans.getTextAnswer();
        }
        if (ans.getOptionId() != null) {
            return q.getOptions().stream()
                    .filter(o -> o.getId().equals(ans.getOptionId()))
                    .map(Option::getText)
                    .findFirst()
                    .orElse(ans.getOptionId().toString());
        }
        return "-";
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }
}
