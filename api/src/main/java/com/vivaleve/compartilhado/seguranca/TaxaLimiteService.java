package com.vivaleve.compartilhado.seguranca;

import com.vivaleve.compartilhado.crypto.TokenDigester;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaxaLimiteService {
    private static final Duration JANELA = Duration.ofMinutes(15);

    private final JdbcTemplate jdbc;
    private final TokenDigester digester;

    public TaxaLimiteService(JdbcTemplate jdbc, TokenDigester digester) {
        this.jdbc = jdbc;
        this.digester = digester;
    }

    // Transação própria: a contagem vale mesmo se o login falhar e a transação externa for desfeita.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Resultado avaliar(String contexto, String email, HttpServletRequest request) {
        String ip = EnderecoCliente.obter(request);
        long falhasEmail = incrementar(chaveEmail(contexto, email, ip), JANELA);
        long falhasIp = incrementar("ip:" + contexto + ":" + digester.hash(ip), JANELA);
        int limiteEmail = 5;
        int limiteIp = 40;
        boolean bloqueado = falhasEmail > limiteEmail || falhasIp > limiteIp;
        long esperaSegundos = bloqueado ? Math.min(300L, 30L * Math.max(1L, falhasEmail - limiteEmail)) : 0L;
        return new Resultado(bloqueado, esperaSegundos, falhasEmail);
    }

    // Limite genérico por chave lógica (ex.: "quiz:escrita:ip:<hash>"); true = dentro do limite.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean permitir(String chave, int limite, Duration janela) {
        return incrementar(chave, janela) <= limite;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void limpar(String contexto, String email, HttpServletRequest request) {
        String ip = EnderecoCliente.obter(request);
        jdbc.update("DELETE FROM taxa_limite WHERE chave_hash = ?",
                digester.hash(chaveEmail(contexto, email, ip)));
    }

    @Scheduled(fixedDelay = 300_000)
    public void removerExpirados() {
        jdbc.update("DELETE FROM taxa_limite WHERE expira_em <= ?", Timestamp.from(Instant.now()));
    }

    private String chaveEmail(String contexto, String email, String ip) {
        return "email:" + contexto + ":" + digester.hash(normalizar(email)) + ":" + digester.hash(ip);
    }

    // Upsert atômico: reinicia o contador quando a janela anterior já expirou.
    private long incrementar(String chave, Duration janela) {
        String hash = digester.hash(chave);
        Timestamp agora = Timestamp.from(Instant.now());
        Timestamp expira = Timestamp.from(Instant.now().plus(janela));
        jdbc.update("""
                INSERT INTO taxa_limite (chave_hash, contador, expira_em) VALUES (?, 1, ?)
                ON DUPLICATE KEY UPDATE
                  contador = IF(expira_em <= ?, 1, contador + 1),
                  expira_em = IF(expira_em <= ?, VALUES(expira_em), expira_em)
                """, hash, expira, agora, agora);
        Long valor = jdbc.queryForObject("SELECT contador FROM taxa_limite WHERE chave_hash = ?", Long.class, hash);
        return valor == null ? 1L : valor;
    }

    private String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public record Resultado(boolean bloqueado, long esperaSegundos, long falhas) {}
}
