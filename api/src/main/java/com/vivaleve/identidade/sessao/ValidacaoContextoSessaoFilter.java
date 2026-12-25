package com.vivaleve.identidade.sessao;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 60)
public class ValidacaoContextoSessaoFilter extends OncePerRequestFilter {
    private final ObjectMapper objectMapper;

    public ValidacaoContextoSessaoFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpSession sessao = request.getSession(false);
        ContextoAcesso esperado = ContextoAcesso.paraCaminho(request.getRequestURI());
        if (sessao != null) {
            Object contexto = sessao.getAttribute(PrefixoCookieHttpSessionIdResolver.ATRIBUTO_CONTEXTO);
            if (contexto == null) {
                sessao.setAttribute(PrefixoCookieHttpSessionIdResolver.ATRIBUTO_CONTEXTO, esperado.valor());
            } else if (!esperado.valor().equals(contexto)) {
                sessao.invalidate();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                objectMapper.writeValue(response.getWriter(), Map.of(
                        "codigo", "SESSAO_CONTEXTO_INVALIDO",
                        "mensagem", "Sessao invalida para este contexto",
                        "timestamp", Instant.now().toString()));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
