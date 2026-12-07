package com.quizarena.quizzes.service;
import com.quizarena.quizzes.model.Quiz;
import com.quizarena.quizzes.repository.QuizRepository;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
@Service
public class QuizService {
    private final QuizRepository repository;
    public QuizService(QuizRepository repository) { this.repository = repository; }
    public List<Quiz> list() { return repository.findAll(); }
    public Quiz get(String id) { return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found")); }
    public record Score(int correct, int total) {}
    public String version(String id) { return entry(id).version(); }
    private QuizRepository.CatalogEntry entry(String id){return repository.entry(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Quiz not found"));}
    public Score score(String id, Map<String,Integer> answers) { return score(id,answers,null); }
    public Score score(String id, Map<String,Integer> answers,String version) {
        var entry=entry(id);
        if(version!=null&&!version.equals(entry.version()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Quiz version changed");
        Quiz quiz = entry.quiz();
        if (answers == null || answers.size() != quiz.questions().size()) throw invalid();
        int correct = 0;
        for (var q : quiz.questions()) {
            Integer chosen = answers.get(q.id());
            if (chosen == null || chosen < 0 || chosen >= q.options().size()) throw invalid();
            if (chosen == entry.solutions().get(q.id())) correct++;
        }
        return new Score(correct, quiz.questions().size());
    }
    private ResponseStatusException invalid() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid answers"); }
}
