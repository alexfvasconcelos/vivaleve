package com.vivaleve.comercial;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.seguranca.EnderecoCliente;
import com.vivaleve.compartilhado.seguranca.TaxaLimiteService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.quiz.QuizService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Checkout público (sem login). O navegador que iniciou o checkout é identificado por cookie próprio.
@RestController
@RequestMapping("/app/checkout")
public class CheckoutController {
    private final CheckoutService checkout;
    private final QuizService quiz;
    private final TaxaLimiteService taxaLimite;
    private final TokenDigester digester;
    private final VivaleveProperties properties;
    private final String nomeCookie;
    private final String nomeCookieQuiz;

    public CheckoutController(CheckoutService checkout, QuizService quiz, TaxaLimiteService taxaLimite, TokenDigester digester,
                              VivaleveProperties properties,
                              @Value("${vivaleve.checkout.cookie:__Host-VivaCheckout}") String nomeCookie,
                              @Value("${vivaleve.quiz.cookie:__Host-VivaQuiz}") String nomeCookieQuiz) {
        this.checkout = checkout;
        this.quiz = quiz;
        this.taxaLimite = taxaLimite;
        this.digester = digester;
        this.properties = properties;
        this.nomeCookie = nomeCookie;
        this.nomeCookieQuiz = nomeCookieQuiz;
    }

    public record IniciarRequest(String plano, String nome, String email, String cpf) {}

    @PostMapping
    public ResponseEntity<Map<String, Object>> iniciar(@RequestBody IniciarRequest body, HttpServletRequest request,
                                                       HttpServletResponse response) {
        limitar(request, "iniciar", 10);
        if (body == null) {
            throw new RegraNegocioException("DADOS_INVALIDOS", "Dados invalidos", HttpStatus.BAD_REQUEST);
        }
        String token = digester.gerarToken();
        // Liga a assinatura ao quiz concluído neste navegador, para preservar as respostas de quem assinar.
        String quizSessao = quiz.sessaoConcluida(cookie(request, nomeCookieQuiz));
        Map<String, Object> estado = checkout.iniciar(token, body.plano(), body.nome(), body.email(), body.cpf(),
                quizSessao);
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(nomeCookie, token)
                .httpOnly(true).secure(properties.sessao().secure()).sameSite("Lax").path("/")
                .maxAge(Duration.ofDays(30)).build().toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(estado);
    }

    @GetMapping("/status")
    public Map<String, Object> status(HttpServletRequest request) {
        limitar(request, "status", 400);
        return checkout.status(cookie(request, nomeCookie));
    }

    // Só existe com pagamento simulado (dev); em sandbox/produção responde 404.
    @PostMapping("/simular-confirmacao")
    public Map<String, Object> simularConfirmacao(HttpServletRequest request) {
        limitar(request, "simular", 30);
        return checkout.simularConfirmacao(cookie(request, nomeCookie));
    }

    private static String cookie(HttpServletRequest request, String nome) {
        Cookie[] cookies = request.getCookies();
        return cookies == null ? null : Arrays.stream(cookies).filter(c -> nome.equals(c.getName()))
                .map(Cookie::getValue).findFirst().orElse(null);
    }

    private void limitar(HttpServletRequest request, String tipo, int limite) {
        String chave = "checkout:" + tipo + ":ip:" + digester.hash(EnderecoCliente.obter(request));
        if (!taxaLimite.permitir(chave, limite, Duration.ofMinutes(15))) {
            throw new RegraNegocioException("LIMITE_EXCEDIDO", "Muitas tentativas; aguarde alguns minutos",
                    HttpStatus.TOO_MANY_REQUESTS);
        }
    }
}
