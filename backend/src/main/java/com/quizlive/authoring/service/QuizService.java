package com.quizlive.authoring.service;

import com.quizlive.authoring.dto.AuthoringDtos.*;
import com.quizlive.authoring.entity.Option;
import com.quizlive.authoring.entity.Question;
import com.quizlive.authoring.entity.Quiz;
import com.quizlive.authoring.repository.QuizRepository;
import com.quizlive.core.entity.User;
import com.quizlive.core.exception.ApiException;
import com.quizlive.core.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuizService {

    private final QuizRepository quizRepository;
    private final UserRepository userRepository;
    private final QuizValidatorService validatorService;

    @Transactional
    public QuizDTO createQuiz(CreateQuizRequest request, UUID hostId) {
        User host = userRepository.findById(hostId)
                .orElseThrow(() -> ApiException.notFound("Host not found"));

        ValidationResultDTO validation = validatorService.validateQuestions(request.getQuestions());

        Quiz quiz = Quiz.builder()
                .host(host)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .category(request.getCategory())
                .status(validation.isValid() ? "VALIDATED" : "DRAFT")
                .validated(validation.isValid())
                .questions(new ArrayList<>())
                .deleted(false)
                .build();

        attachQuestions(quiz, request.getQuestions());
        quiz = quizRepository.save(quiz);
        return mapToDTO(quiz);
    }

    @Transactional(readOnly = true)
    public Page<QuizDTO> getHostQuizzes(UUID hostId, Pageable pageable) {
        User host = userRepository.findById(hostId)
                .orElseThrow(() -> ApiException.notFound("Host not found"));
        Page<Quiz> quizzes = quizRepository.findByHostAndDeletedFalseOrderByUpdatedAtDesc(host, pageable);
        quizzes.forEach(q -> {
            q.getQuestions().size();
            q.getQuestions().forEach(question -> question.getOptions().size());
        });
        return quizzes.map(this::mapToDTO);
    }

    @Transactional(readOnly = true)
    public QuizDTO getQuizById(UUID quizId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (Boolean.TRUE.equals(quiz.getDeleted())) {
            throw ApiException.notFound("Quiz not found");
        }
        quiz.getQuestions().size();
        quiz.getQuestions().forEach(q -> q.getOptions().size());
        return mapToDTO(quiz);
    }

    @Transactional
    public QuizDTO updateQuiz(UUID quizId, CreateQuizRequest request, UUID actorId, boolean isAdmin) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));

        if (!isAdmin && !quiz.getHost().getId().equals(actorId)) {
            throw ApiException.forbidden("Not authorized to update this quiz");
        }

        ValidationResultDTO validation = validatorService.validateQuestions(request.getQuestions());

        quiz.setTitle(request.getTitle().trim());
        quiz.setDescription(request.getDescription());
        quiz.setCategory(request.getCategory());
        quiz.setValidated(validation.isValid());
        if (!"PUBLISHED".equals(quiz.getStatus()) || !validation.isValid()) {
            quiz.setStatus(validation.isValid() ? "VALIDATED" : "DRAFT");
        }

        quiz.getQuestions().clear();
        attachQuestions(quiz, request.getQuestions());

        quiz = quizRepository.save(quiz);
        return mapToDTO(quiz);
    }

    @Transactional
    public ValidationResultDTO validateQuiz(UUID quizId, UUID actorId, boolean isAdmin) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (!isAdmin && !quiz.getHost().getId().equals(actorId)) {
            throw ApiException.forbidden("Not authorized to validate this quiz");
        }

        List<QuestionRequest> reqs = quiz.getQuestions().stream().map(q -> {
            QuestionRequest qr = new QuestionRequest();
            qr.setType(q.getType());
            qr.setText(q.getText());
            qr.setAcceptedAnswers(q.getAcceptedAnswers());
            qr.setExplanation(q.getExplanation());
            qr.setTimeLimitSeconds(q.getTimeLimitSeconds());
            qr.setPoints(q.getPoints());
            qr.setSpeedBonusEnabled(q.getSpeedBonusEnabled());
            qr.setOrderIndex(q.getOrderIndex());
            qr.setOptions(q.getOptions().stream().map(o -> {
                OptionRequest or = new OptionRequest();
                or.setText(o.getText());
                or.setIsCorrect(o.getIsCorrect());
                or.setOrderIndex(o.getOrderIndex());
                return or;
            }).toList());
            return qr;
        }).toList();

        ValidationResultDTO result = validatorService.validateQuestions(reqs);
        quiz.setValidated(result.isValid());
        if (result.isValid() && "DRAFT".equals(quiz.getStatus())) {
            quiz.setStatus("VALIDATED");
        } else if (!result.isValid()) {
            quiz.setStatus("DRAFT");
        }
        quizRepository.save(quiz);
        return result;
    }

    @Transactional
    public QuizDTO publishQuiz(UUID quizId, UUID actorId, boolean isAdmin) {
        ValidationResultDTO validation = validateQuiz(quizId, actorId, isAdmin);
        if (!validation.isValid()) {
            throw ApiException.badRequest("Quiz must pass validation before publishing: "
                    + validation.getErrors().get(0).getMessage());
        }
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        quiz.setValidated(true);
        quiz.setStatus("PUBLISHED");
        quiz = quizRepository.save(quiz);
        return mapToDTO(quiz);
    }

    @Transactional
    public void deleteQuiz(UUID quizId, UUID actorId, boolean isAdmin) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> ApiException.notFound("Quiz not found"));
        if (!isAdmin && !quiz.getHost().getId().equals(actorId)) {
            throw ApiException.forbidden("Not authorized to delete this quiz");
        }
        quiz.setDeleted(true);
        quizRepository.save(quiz);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDemoQuizIfEmpty() {
        if (quizRepository.countByDeletedFalse() > 0) return;
        User host = userRepository.findByEmail("host@quizarena.local").orElse(null);
        if (host == null) return;

        CreateQuizRequest req = new CreateQuizRequest();
        req.setTitle("Classroom Warmup: Web & CS Fundamentals");
        req.setDescription("Showcases all 4 question types: MCQ, True/False, Text Answer, and Live Poll.");
        req.setCategory("Computer Science");

        QuestionRequest q1 = new QuestionRequest();
        q1.setType("MCQ");
        q1.setText("Which protocol powers real-time full-duplex communication in Live Quiz Arena?");
        q1.setTimeLimitSeconds(20);
        q1.setPoints(100);
        q1.setExplanation("WebSocket (with STOMP messaging) maintains a persistent bidirectional channel.");
        q1.setOptions(List.of(
                opt("WebSocket / STOMP", true, 0),
                opt("SMTP", false, 1),
                opt("FTP", false, 2),
                opt("SNMP", false, 3)
        ));

        QuestionRequest q2 = new QuestionRequest();
        q2.setType("TRUE_FALSE");
        q2.setText("Server-authoritative deadlines prevent clients from submitting answers after time expires.");
        q2.setTimeLimitSeconds(15);
        q2.setPoints(100);
        q2.setExplanation("Yes — TaskScheduler closes the round on the server clock.");
        q2.setOptions(List.of(
                opt("True", true, 0),
                opt("False", false, 1)
        ));

        QuestionRequest q3 = new QuestionRequest();
        q3.setType("TEXT_ANSWER");
        q3.setText("Which HTTP status code indicates a newly created resource (e.g., POST /api/quizzes)?");
        q3.setAcceptedAnswers("201|201 created|created");
        q3.setTimeLimitSeconds(25);
        q3.setPoints(150);
        q3.setExplanation("HTTP 201 Created.");

        QuestionRequest q4 = new QuestionRequest();
        q4.setType("POLL");
        q4.setText("How confident are you with today's topic before we dive deeper?");
        q4.setTimeLimitSeconds(15);
        q4.setPoints(0);
        q4.setSpeedBonusEnabled(false);
        q4.setOptions(List.of(
                opt("Very confident", false, 0),
                opt("Somewhat confident", false, 1),
                opt("Need a quick recap", false, 2)
        ));

        req.setQuestions(List.of(q1, q2, q3, q4));
        QuizDTO created = createQuiz(req, host.getId());
        publishQuiz(created.getId(), host.getId(), false);
        log.info("Seeded sample published quiz: {}", created.getTitle());
    }

    private OptionRequest opt(String text, boolean correct, int order) {
        OptionRequest o = new OptionRequest();
        o.setText(text);
        o.setIsCorrect(correct);
        o.setOrderIndex(order);
        return o;
    }

    private void attachQuestions(Quiz quiz, List<QuestionRequest> requests) {
        if (requests == null) return;
        for (int i = 0; i < requests.size(); i++) {
            QuestionRequest qReq = requests.get(i);
            String type = qReq.getType() != null ? qReq.getType().trim().toUpperCase() : "MCQ";
            int points = "POLL".equals(type) ? 0 : (qReq.getPoints() != null ? qReq.getPoints() : 100);

            Question question = Question.builder()
                    .quiz(quiz)
                    .type(type)
                    .text(qReq.getText().trim())
                    .acceptedAnswers("TEXT_ANSWER".equals(type) ? qReq.getAcceptedAnswers() : null)
                    .explanation(qReq.getExplanation())
                    .timeLimitSeconds(qReq.getTimeLimitSeconds() != null ? qReq.getTimeLimitSeconds() : 20)
                    .points(points)
                    .speedBonusEnabled(!"POLL".equals(type) && !Boolean.FALSE.equals(qReq.getSpeedBonusEnabled()))
                    .orderIndex(qReq.getOrderIndex() != null ? qReq.getOrderIndex() : i)
                    .options(new ArrayList<>())
                    .build();

            if ("TRUE_FALSE".equals(type) && (qReq.getOptions() == null || qReq.getOptions().isEmpty())) {
                question.getOptions().add(Option.builder().question(question).text("True").isCorrect(true).orderIndex(0).build());
                question.getOptions().add(Option.builder().question(question).text("False").isCorrect(false).orderIndex(1).build());
            } else if (!"TEXT_ANSWER".equals(type) && qReq.getOptions() != null) {
                int optIdx = 0;
                for (OptionRequest oReq : qReq.getOptions()) {
                    if (oReq.getText() != null && !oReq.getText().trim().isEmpty()) {
                        boolean isCorrect = !"POLL".equals(type) && Boolean.TRUE.equals(oReq.getIsCorrect());
                        question.getOptions().add(Option.builder()
                                .question(question)
                                .text(oReq.getText().trim())
                                .isCorrect(isCorrect)
                                .orderIndex(oReq.getOrderIndex() != null ? oReq.getOrderIndex() : optIdx++)
                                .build());
                    }
                }
            }
            quiz.getQuestions().add(question);
        }
    }

    public QuizDTO mapToDTO(Quiz quiz) {
        return QuizDTO.builder()
                .id(quiz.getId())
                .title(quiz.getTitle())
                .description(quiz.getDescription())
                .category(quiz.getCategory())
                .status(quiz.getStatus())
                .validated(quiz.getValidated())
                .hostId(quiz.getHost() != null ? quiz.getHost().getId() : null)
                .hostName(quiz.getHost() != null ? quiz.getHost().getDisplayName() : null)
                .questions(quiz.getQuestions().stream().map(this::mapQuestionToDTO).collect(Collectors.toList()))
                .createdAt(quiz.getCreatedAt())
                .updatedAt(quiz.getUpdatedAt())
                .build();
    }

    public QuestionDTO mapQuestionToDTO(Question q) {
        return QuestionDTO.builder()
                .id(q.getId())
                .type(q.getType())
                .text(q.getText())
                .acceptedAnswers(q.getAcceptedAnswers())
                .explanation(q.getExplanation())
                .timeLimitSeconds(q.getTimeLimitSeconds())
                .points(q.getPoints())
                .speedBonusEnabled(q.getSpeedBonusEnabled())
                .orderIndex(q.getOrderIndex())
                .options(q.getOptions().stream().map(o -> OptionDTO.builder()
                        .id(o.getId())
                        .text(o.getText())
                        .isCorrect(o.getIsCorrect())
                        .orderIndex(o.getOrderIndex())
                        .build()).collect(Collectors.toList()))
                .build();
    }
}
