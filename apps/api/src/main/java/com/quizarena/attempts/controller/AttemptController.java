package com.quizarena.attempts.controller;
import com.quizarena.attempts.service.AttemptService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/attempts")
public class AttemptController {
    private final AttemptService service;
    public AttemptController(AttemptService service) { this.service=service; }
    public record Start(String attemptId,String setId) {}
    public record Submit(Map<String,Integer> answers) {}
    @PostMapping public AttemptService.View start(@RequestHeader("X-Quiz-Guest") String guest,@RequestBody Start request) {
        return service.start(guest,request.attemptId(),request.setId());
    }
    @GetMapping("/{id}") public AttemptService.View get(@RequestHeader("X-Quiz-Guest") String guest,@PathVariable String id) {
        return service.get(guest,id);
    }
    @PostMapping("/{id}/submit") public AttemptService.View submit(@RequestHeader("X-Quiz-Guest") String guest,@PathVariable String id,@RequestBody Submit request) {
        return service.submit(guest,id,request.answers());
    }
}
