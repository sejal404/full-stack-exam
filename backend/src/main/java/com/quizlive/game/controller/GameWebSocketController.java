package com.quizlive.game.controller;

import com.quizlive.game.dto.GameDtos.AnswerSubmissionRequest;
import com.quizlive.game.service.GameService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import java.util.UUID;

@Controller
@RequiredArgsConstructor
@Slf4j
public class GameWebSocketController {

    private final GameService gameService;

    @MessageMapping("/games/{id}/answer")
    public void submitAnswer(@DestinationVariable UUID id, AnswerSubmissionRequest payload) {
        log.debug("STOMP /app/games/{}/answer from participant {}", id, payload.getParticipantId());
        gameService.handleAnswerSubmission(id, payload);
    }
}
