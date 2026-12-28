package com.vivaleve.quiz;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// Funil agregado do quiz para a equipe (cadeia do painel: admin ou nutricionista).
@RestController
public class FunilController {
    private final QuizService quiz;

    public FunilController(QuizService quiz) {
        this.quiz = quiz;
    }

    @GetMapping("/painel/quiz/funil")
    public List<Map<String, Object>> funil() {
        return quiz.funil();
    }

    @GetMapping("/painel/quiz/navegacao")
    public Map<String, Object> navegacao() {
        return quiz.navegacao();
    }
}
