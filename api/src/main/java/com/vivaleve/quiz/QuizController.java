package com.vivaleve.quiz;

import com.fasterxml.jackson.databind.JsonNode;
import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.compartilhado.seguranca.TaxaLimiteService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Rotas públicas do quiz (sem login). CSRF continua ativo pela cadeia do app.
@RestController
@RequestMapping("/app/quiz")
public class QuizController {
    private static final Duration JANELA = Duration.ofMinutes(15);

    private final QuizService quiz;
    private final TaxaLimiteService taxaLimite;
    private final TokenDigester digester;
    private final VivaleveProperties properties;
    private final String nomeCookie;
    private final int diasRetencao;

    public QuizController(QuizService quiz, TaxaLimiteService taxaLimite, TokenDigester digester,
                          VivaleveProperties properties,
                          @Value("${vivaleve.quiz.cookie:__Host-VivaQuiz}") String nomeCookie,
                          @Value("${vivaleve.quiz.retencao-dias:7}") int diasRetencao) {
        this.quiz = quiz;
        this.taxaLimite = taxaLimite;
        this.digester = digester;
        this.properties = properties;
        this.nomeCookie = nomeCookie;
        this.diasRetencao = diasRetencao;
    }

    public record RespostaRequest(JsonNode valor) {}
    public record ConsentimentoRequest(boolean aceito) {}
    public record EmailRequest(String email, boolean aceitaMarketing) {}
    public record NavegacaoRequest(String etapa, String tipo) {}

    @PostMapping("/sessoes/atual/navegacao")
    public ResponseEntity<Void> navegacao(@RequestBody NavegacaoRequest body, HttpServletRequest request) {
        limitar(request, "navegacao", 300);
        quiz.registrarNavegacao(token(request), body.etapa(), body.tipo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/atual")
    public QuizService.Estrutura atual(HttpServletRequest request) {
        limitar(request, "leitura", 300);
        return quiz.estrutura();
    }

    @PostMapping("/sessoes")
    public ResponseEntity<Map<String, Object>> criar(HttpServletRequest request, HttpServletResponse response) {
        limitar(request, "sessao", 30);
        String token = quiz.criarSessao();
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(nomeCookie, token)
                .httpOnly(true).secure(properties.sessao().secure()).sameSite("Lax").path("/")
                .maxAge(Duration.ofDays(diasRetencao)).build().toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(quiz.estado(token));
    }

    @GetMapping("/sessoes/atual")
    public Map<String, Object> estado(HttpServletRequest request) {
        limitar(request, "leitura", 300);
        return quiz.estado(token(request));
    }

    @PutMapping("/sessoes/atual/respostas/{codigo}")
    public Map<String, Object> responder(@PathVariable String codigo, @RequestBody RespostaRequest body,
                                         HttpServletRequest request, HttpServletResponse response) {
        limitar(request, "escrita", 200);
        String token = token(request);
        if ("menor".equals(quiz.responder(token, codigo, body == null ? null : body.valor()))) {
            expirarCookie(response);
            return Map.of("estado", "encerrado_menor_idade");
        }
        return quiz.estado(token);
    }

    @PostMapping("/sessoes/atual/consentimento-saude")
    public Map<String, Object> consentimento(@RequestBody ConsentimentoRequest body, HttpServletRequest request) {
        limitar(request, "escrita", 200);
        String token = token(request);
        quiz.consentimentoSaude(token, body != null && body.aceito(), EnderecoCliente.obter(request));
        return quiz.estado(token);
    }

    @PostMapping("/sessoes/atual/email")
    public Map<String, Object> email(@RequestBody EmailRequest body, HttpServletRequest request) {
        limitar(request, "escrita", 200);
        String token = token(request);
        quiz.registrarEmail(token, body == null ? null : body.email(), body != null && body.aceitaMarketing());
        return quiz.estado(token);
    }

    @PostMapping("/sessoes/atual/concluir")
    public Map<String, Object> concluir(HttpServletRequest request) {
        limitar(request, "escrita", 200);
        String token = token(request);
        quiz.concluir(token);
        return quiz.estado(token);
    }

    private String token(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies).filter(c -> nomeCookie.equals(c.getName())).map(Cookie::getValue)
                .findFirst().orElse(null);
    }

    private void expirarCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(nomeCookie, "")
                .httpOnly(true).secure(properties.sessao().secure()).sameSite("Lax").path("/")
                .maxAge(0).build().toString());
    }

    private void limitar(HttpServletRequest request, String tipo, int limite) {
        String chave = "quiz:" + tipo + ":ip:" + digester.hash(EnderecoCliente.obter(request));
        if (!taxaLimite.permitir(chave, limite, JANELA)) {
            throw new RegraNegocioException("LIMITE_EXCEDIDO", "Muitas requisicoes; tente novamente em alguns minutos",
                    HttpStatus.TOO_MANY_REQUESTS);
        }
    }
}
