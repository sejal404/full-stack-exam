package com.quizlive.game.controller;

import com.quizlive.core.entity.User;
import com.quizlive.game.dto.GameDtos.*;
import com.quizlive.game.service.GameService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;

    @PostMapping
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<GameStateSnapshot> createGame(@RequestBody CreateGameRequest request,
                                                        @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(gameService.createGame(request, user.getId(), isAdmin));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<List<GameSummaryItem>> getHostGames(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(gameService.getHostGames(user.getId()));
    }

    @GetMapping("/my-history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<Map<String, Object>>> getMyHistory(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(gameService.getMyHistory(user.getId()));
    }

    @GetMapping("/{id}/state")
    public ResponseEntity<GameStateSnapshot> getStateById(@PathVariable UUID id,
                                                          @RequestParam(required = false) UUID participantId) {
        return ResponseEntity.ok(gameService.getStateById(id, participantId));
    }

    @GetMapping("/pin/{pin}/state")
    public ResponseEntity<GameStateSnapshot> getStateByPin(@PathVariable String pin,
                                                           @RequestParam(required = false) UUID participantId) {
        return ResponseEntity.ok(gameService.getStateByPin(pin, participantId));
    }

    @PostMapping("/{pin}/join")
    public ResponseEntity<JoinGameResponse> joinByPin(@PathVariable String pin,
                                                      @RequestBody JoinGameRequest request,
                                                      @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(gameService.joinByPin(pin, request, user));
    }

    @PostMapping("/{pin}/reconnect")
    public ResponseEntity<GameStateSnapshot> reconnect(@PathVariable String pin,
                                                       @RequestBody ReconnectRequest request) {
        return ResponseEntity.ok(gameService.reconnect(pin, request));
    }

    @GetMapping("/{pin}/qr")
    public ResponseEntity<byte[]> getQrCode(@PathVariable String pin) throws Exception {
        byte[] qr = gameService.generateQrCode(pin);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(qr);
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<GameStateSnapshot> startGame(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(gameService.startGame(id, user.getId(), isAdmin));
    }

    @PostMapping("/{id}/reveal")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<GameStateSnapshot> revealNow(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(gameService.revealNow(id, user.getId(), isAdmin));
    }

    @PostMapping("/{id}/next")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<GameStateSnapshot> nextStep(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(gameService.nextStep(id, user.getId(), isAdmin));
    }

    @PostMapping("/{id}/end")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<GameStateSnapshot> endGame(@PathVariable UUID id, @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        return ResponseEntity.ok(gameService.endGame(id, user.getId(), isAdmin));
    }

    @PatchMapping("/{id}/auto-advance")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<GameStateSnapshot> setAutoAdvance(@PathVariable UUID id,
                                                            @RequestBody Map<String, Boolean> body,
                                                            @AuthenticationPrincipal User user) {
        boolean isAdmin = "ROLE_ADMIN".equals(user.getRole());
        boolean enabled = Boolean.TRUE.equals(body.get("autoAdvance"));
        return ResponseEntity.ok(gameService.setAutoAdvance(id, enabled, user.getId(), isAdmin));
    }

    @PostMapping("/{id}/answer")
    public ResponseEntity<AnswerAck> submitAnswerRest(@PathVariable UUID id,
                                                      @RequestBody AnswerSubmissionRequest request) {
        return ResponseEntity.ok(gameService.handleAnswerSubmission(id, request));
    }
}
