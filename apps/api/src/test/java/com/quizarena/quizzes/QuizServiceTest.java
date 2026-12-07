package com.quizarena.quizzes;
import com.quizarena.quizzes.repository.QuizRepository;
import com.quizarena.quizzes.service.QuizService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class QuizServiceTest {
    private final QuizService service = new QuizService(new QuizRepository());
    @Test void scoresCorrectAnswers() {
        assertEquals(new QuizService.Score(3,3), service.score("aws-basics", Map.of("q1",1,"q2",0,"q3",2)));
    }
    @Test void rejectsIncompleteAnswers() {
        assertThrows(ResponseStatusException.class, () -> service.score("aws-basics", Map.of("q1",1)));
    }
    @Test void rejectsOutOfRangeAnswers() {
        assertThrows(ResponseStatusException.class, () -> service.score("aws-basics", Map.of("q1",99,"q2",0,"q3",2)));
    }
    @Test void unknownQuizFails() {
        assertThrows(ResponseStatusException.class, () -> service.get("unknown"));
    }
}
