package com.quizarena.quizzes.controller;
import com.quizarena.quizzes.model.Quiz;
import com.quizarena.quizzes.service.QuizService;
import java.util.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/sets")
public class QuizController {
    private final QuizService service;
    public QuizController(QuizService service) { this.service = service; }
    @GetMapping public List<Quiz> list() { return service.list(); }
    @GetMapping("/{id}") public Quiz get(@PathVariable String id) { return service.get(id); }
    public record Submission(Map<String,Integer> answers) {}
    @PostMapping("/{id}/score") public QuizService.Score score(@PathVariable String id, @RequestBody Submission submission) { return service.score(id, submission.answers()); }
}
