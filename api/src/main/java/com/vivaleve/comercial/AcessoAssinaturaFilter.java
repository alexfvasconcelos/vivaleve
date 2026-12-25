package com.vivaleve.comercial;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.identidade.servico.SessaoService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.web.filter.OncePerRequestFilter;

// O conteúdo pago (plano, diário, progresso, perfil) exige assinatura ativa ou cancelada dentro do período pago.
// Reembolsada = acesso encerrado. Conta e assinatura continuam acessíveis para consulta e exportação.
public class AcessoAssinaturaFilter extends OncePerRequestFilter {
    private static final List<String> PROTEGIDAS = List.of("/app/plano", "/app/diario", "/app/progresso",
            "/app/alimentos", "/app/me/perfil");

    private final AssinaturaService assinaturas;
    private final ObjectMapper json;

    public AcessoAssinaturaFilter(AssinaturaService assinaturas, ObjectMapper json) {
        this.assinaturas = assinaturas;
        this.json = json;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI();
        return PROTEGIDAS.stream().noneMatch(p -> caminho.equals(p) || caminho.startsWith(p + "/") || caminho.startsWith(p + "?"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpSession sessao = request.getSession(false);
        Object usuarioId = sessao == null ? null : sessao.getAttribute(SessaoService.ATRIBUTO_USUARIO_ID);
        if (usuarioId instanceof Long id && !assinaturas.temAcesso(id)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json;charset=UTF-8");
            json.writeValue(response.getWriter(), Map.of("codigo", "ASSINATURA_INATIVA",
                    "mensagem", "Sua assinatura não está ativa. Veja os detalhes em Minha conta.",
                    "timestamp", Instant.now().toString()));
            return;
        }
        chain.doFilter(request, response);
    }
}
