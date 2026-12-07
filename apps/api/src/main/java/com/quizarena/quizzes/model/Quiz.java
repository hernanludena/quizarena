package com.quizarena.quizzes.model;
import java.util.List;
public record Quiz(String id, String title, List<Question> questions) {
    public record Question(String id, String text, List<String> options) {}
}
