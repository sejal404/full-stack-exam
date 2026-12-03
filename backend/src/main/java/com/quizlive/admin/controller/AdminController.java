package com.quizlive.admin.controller;

import com.quizlive.admin.service.AdminService;
import com.quizlive.core.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        return ResponseEntity.ok(adminService.getOverview());
    }

    @GetMapping("/users")
    public ResponseEntity<List<Map<String, Object>>> users() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<Map<String, Object>> updateRole(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(adminService.updateUserRole(id, body.get("role")));
    }

    @PatchMapping("/users/{id}/toggle-active")
    public ResponseEntity<Map<String, Object>> toggleActive(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.toggleUserStatus(id));
    }

    @GetMapping("/quizzes")
    public ResponseEntity<List<Map<String, Object>>> quizzes() {
        return ResponseEntity.ok(adminService.listQuizzes());
    }

    @DeleteMapping("/quizzes/{id}")
    public ResponseEntity<Void> deleteQuiz(@PathVariable UUID id) {
        adminService.deleteQuiz(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/games")
    public ResponseEntity<List<Map<String, Object>>> games() {
        return ResponseEntity.ok(adminService.listGames());
    }

    @PostMapping("/games/{id}/force-end")
    public ResponseEntity<Void> forceEndGame(@PathVariable UUID id, @AuthenticationPrincipal User admin) {
        adminService.forceEndGame(id, admin.getId());
        return ResponseEntity.noContent().build();
    }
}
