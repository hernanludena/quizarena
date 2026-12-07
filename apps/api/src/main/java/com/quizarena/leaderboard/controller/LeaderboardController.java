package com.quizarena.leaderboard.controller;
import com.quizarena.leaderboard.repository.LeaderboardRepository;
import com.quizarena.quizzes.service.QuizService;
import org.springframework.web.bind.annotation.*;
@RestController
public class LeaderboardController {
    private final LeaderboardRepository repository;
    private final QuizService quizzes;
    public LeaderboardController(LeaderboardRepository repository,QuizService quizzes) { this.repository=repository; this.quizzes=quizzes; }
    @GetMapping("/api/leaderboard") public LeaderboardRepository.Page top(@RequestParam String setId,@RequestParam(required=false) String cursor) {
        quizzes.get(setId); return repository.top(setId,cursor);
    }
}
