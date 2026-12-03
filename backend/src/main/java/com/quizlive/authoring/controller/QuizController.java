package com.quizlive.authoring.controller;

import com.quizlive.authoring.dto.AuthoringDtos.*;
import com.quizlive.authoring.service.QuizService;
import com.quizlive.authoring.service.QuizValidatorService;
import com.quizlive.core.entity.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/quizzes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
public class QuizController {

    private final QuizService quizService;
    private final QuizValidatorService validatorService;

    @GetMapping
    public ResponseEntity<Page<QuizDTO>> getQuizzes(@AuthenticationPrincipal User user, Pageable pageable) {
        return ResponseEntity.ok(quizService.getHostQuizzes(user.getId(), pageable));
    }

    @PostMapping
    public ResponseEntity<QuizDTO> createQuiz(@Valid @RequestBody CreateQuizRequest request,
                                              @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quizService.createQuiz(request, user.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<QuizDTO> getQuiz(@PathVariable UUID id) {
        return ResponseEntity.ok(quizService.getQuizById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<QuizDTO> updateQuiz(@PathVariable UUID id,
                                              @Valid @RequestBody CreateQuizRequest request,
                                              @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(quizService.updateQuiz(id, request, user.getId(), isAdmin));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteQuiz(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        quizService.deleteQuiz(id, user.getId(), isAdmin);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/validate")
    public ResponseEntity<ValidationResultDTO> validatePayload(@RequestBody CreateQuizRequest request) {
        return ResponseEntity.ok(validatorService.validateQuestions(request.getQuestions()));
    }

    @PostMapping("/{id}/validate")
    public ResponseEntity<ValidationResultDTO> validateSavedQuiz(@PathVariable UUID id,
                                                                 @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(quizService.validateQuiz(id, user.getId(), isAdmin));
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<QuizDTO> publishQuiz(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(quizService.publishQuiz(id, user.getId(), isAdmin));
    }
}
