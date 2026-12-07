package com.quizarena.attempts.controller;
import com.quizarena.attempts.service.AttemptService;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/attempts")
public class AttemptController {
    private final AttemptService service;
    public AttemptController(AttemptService service) { this.service=service; }
    public record Start(String attemptId,String setId) {}
    public record Submit(Map<String,Integer> answers) {}
    @GetMapping public AttemptService.History history(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) String cursor) { return service.history(jwt.getSubject(),cursor); }
    @PostMapping public AttemptService.View start(@AuthenticationPrincipal Jwt jwt,@RequestBody Start request) {
        return service.start(jwt.getSubject(),request.attemptId(),request.setId());
    }
    @GetMapping("/{id}") public AttemptService.View get(@AuthenticationPrincipal Jwt jwt,@PathVariable String id) {
        return service.get(jwt.getSubject(),id);
    }
    @PostMapping("/{id}/submit") public AttemptService.View submit(@AuthenticationPrincipal Jwt jwt,@PathVariable String id,@RequestBody Submit request) {
        return service.submit(jwt.getSubject(),id,request.answers());
    }
}
