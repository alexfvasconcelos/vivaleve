package com.vivaleve.compartilhado.seguranca;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

// Fail-closed: sem banco não há como validar a sessão (Spring Session JDBC), então nada é atendido.
// Ordem anterior ao SessionRepositoryFilter, para também capturar falhas ao gravar a sessão.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class SessaoDisponibilidadeFilter extends OncePerRequestFilter {
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;

    public SessaoDisponibilidadeFilter(DataSource dataSource, ObjectMapper objectMapper) {
        this.dataSource = dataSource;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!bancoDisponivel()) {
            responderIndisponivel(response);
            return;
        }
        try {
            chain.doFilter(request, response);
        } catch (DataAccessException ex) {
            if (response.isCommitted()) {
                throw ex;
            }
            response.reset();
            responderIndisponivel(response);
        }
    }

    private boolean bancoDisponivel() {
        try (Connection conexao = dataSource.getConnection()) {
            return conexao.isValid(2);
        } catch (SQLException | RuntimeException ex) {
            return false;
        }
    }

    private void responderIndisponivel(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of(
                "codigo", "SESSAO_INDISPONIVEL",
                "mensagem", "Servico temporariamente indisponivel",
                "timestamp", Instant.now().toString()));
    }
}
