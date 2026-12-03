package com.quizlive.report.controller;

import com.quizlive.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/{id}/report.csv")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<byte[]> downloadCsvReport(@PathVariable UUID id) {
        byte[] csv = reportService.generateCsvReport(id);
        String pin = reportService.getPinForGame(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"quiz-arena-" + pin + "-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/{id}/analytics")
    @PreAuthorize("hasAnyRole('HOST', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> getGameAnalytics(@PathVariable UUID id) {
        return ResponseEntity.ok(reportService.getGameAnalytics(id));
    }
}
