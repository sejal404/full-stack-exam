package com.quizlive.authoring.controller;

import com.quizlive.authoring.dto.AuthoringDtos.*;
import com.quizlive.authoring.service.DraftGeneratorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/quizzes/drafts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
public class DraftGeneratorController {

    private final DraftGeneratorService draftGeneratorService;

    @PostMapping("/topic")
    public ResponseEntity<DraftGenerationResponse> generateFromTopic(@Valid @RequestBody TopicDraftRequest request) {
        return ResponseEntity.ok(draftGeneratorService.generateFromTopic(
                request.getTopic(), request.getCount(), request.getTypes()));
    }

    @PostMapping(value = "/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DraftGenerationResponse> generateFromPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "count", defaultValue = "5") int count,
            @RequestParam(value = "types", required = false) List<String> types) {
        return ResponseEntity.ok(draftGeneratorService.generateFromPdf(file, count, types));
    }
}
