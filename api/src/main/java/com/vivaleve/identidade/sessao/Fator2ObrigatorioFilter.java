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
import com.vivaleve.identidade.servico.SessaoService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class Fator2ObrigatorioFilter extends OncePerRequestFilter {
    private final ObjectMapper objectMapper;

    public Fator2ObrigatorioFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String caminho = request.getRequestURI();
        boolean liberado = caminho.startsWith("/painel/2fa/")
                || caminho.equals("/painel/auth/logout")
                || caminho.equals("/painel/auth/me")
                || caminho.equals("/painel/auth/csrf")
                // Rotas de entrada: uma sessão antiga com 2FA pendente não pode impedir novo login.
                || caminho.equals("/painel/auth/login")
                || caminho.equals("/painel/auth/bootstrap")
                || caminho.equals("/painel/convites/aceitar");
        var autenticacao = SecurityContextHolder.getContext().getAuthentication();
        boolean autenticado = autenticacao != null && autenticacao.isAuthenticated()
                && !(autenticacao instanceof org.springframework.security.authentication.AnonymousAuthenticationToken);
        if (!liberado && autenticado) {
            HttpSession sessao = request.getSession(false);
            Object fator2 = sessao == null ? null : sessao.getAttribute(SessaoService.ATRIBUTO_FATOR2);
            if (!Boolean.TRUE.equals(fator2)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                objectMapper.writeValue(response.getWriter(), Map.of(
                        "codigo", "FATOR2_PENDENTE",
                        "mensagem", "Conclua a verificacao em duas etapas",
                        "timestamp", Instant.now().toString()));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
