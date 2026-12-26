package com.mailanalyzer.controller;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.service.AnalysisService;
import com.mailanalyzer.service.ContentType;
import com.mailanalyzer.service.RateLimiter;
import com.mailanalyzer.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Duration;
import java.util.Optional;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private static final int MAX_CONTENT_LENGTH = 20_000;

    private final AnalysisService analysisService;
    private final UserService userService;

    // Her analiz ücretli bir Gemini isteğidir.
    private final RateLimiter perMinute = new RateLimiter(10, Duration.ofMinutes(1));
    private final RateLimiter perDay = new RateLimiter(100, Duration.ofDays(1));

    public AnalysisController(AnalysisService analysisService, UserService userService) {
        this.analysisService = analysisService;
        this.userService = userService;
    }

    @PostMapping("/save")
    public ResponseEntity<?> saveAnalysis(@RequestBody AnalysisRequest request, Principal principal) {
        Optional<User> user = userService.findByEmail(principal.getName());
        if (user.isEmpty()) {
            return ResponseEntity.badRequest().body("Kullanıcı bulunamadı!");
        }
        String content = request.content();
        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest().body("Analiz metni boş olamaz.");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            return ResponseEntity.badRequest().body("Analiz metni en fazla " + MAX_CONTENT_LENGTH + " karakter olabilir.");
        }
        ContentType type;
        try {
            type = request.contentType() == null ? ContentType.EMAIL : ContentType.valueOf(request.contentType());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body("İçerik türü EMAIL veya URL olmalıdır.");
        }
        String key = user.get().getId().toString();
        if (!perMinute.tryAcquire(key) || !perDay.tryAcquire(key)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Çok fazla analiz istediniz, lütfen daha sonra tekrar deneyin.");
        }

        // PostgreSQL metin alanları NUL karakterini kabul etmez.
        return ResponseEntity.ok(AnalysisResponse.of(
                analysisService.analyzeAndSave(user.get(), type, content.replace("\u0000", ""))));
    }

    @GetMapping("/history")
    public ResponseEntity<?> getUserHistory(Principal principal) {
        Optional<User> user = userService.findByEmail(principal.getName());
        if (user.isEmpty()) {
            return ResponseEntity.badRequest().body("Kullanıcı bulunamadı!");
        }
        return ResponseEntity.ok(analysisService.getUserAnalyses(user.get().getId()).stream().map(HistoryItem::of).toList());
    }

    @GetMapping("/stats")
    public AnalysisService.SystemStats getSystemStats() {
        return analysisService.getSystemStats();
    }
}
