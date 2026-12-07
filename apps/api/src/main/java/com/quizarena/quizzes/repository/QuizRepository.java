package com.quizarena.quizzes.repository;
import com.quizarena.quizzes.model.Quiz;
import java.util.*;
import org.springframework.stereotype.Repository;
@Repository
public class QuizRepository {
    private final Quiz quiz = new Quiz("aws-basics", "AWS Serverless Fundamentals", List.of(
        new Quiz.Question("q1", "¿Qué servicio ejecuta código bajo demanda?", List.of("S3", "Lambda", "Route 53")),
        new Quiz.Question("q2", "¿Qué servicio entrega contenido desde una CDN?", List.of("CloudFront", "DynamoDB", "IAM")),
        new Quiz.Question("q3", "¿Qué base de datos NoSQL administrada usaremos?", List.of("RDS", "EKS", "DynamoDB"))
    ));
    private final Map<String, Integer> solutions = Map.of("q1", 1, "q2", 0, "q3", 2);
    public List<Quiz> findAll() { return List.of(quiz); }
    public Optional<Quiz> findById(String id) { return quiz.id().equals(id) ? Optional.of(quiz) : Optional.empty(); }
    public int answerFor(String questionId) { return solutions.get(questionId); }
}
