package com.vivaleve.compartilhado.auditoria;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import java.time.Clock;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuditoriaService {
    public static final String SUCESSO = "sucesso";
    public static final String FALHA = "falha";
    public static final String BLOQUEADO = "bloqueado";

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);

    private final AuditoriaEventoRepository repositorio;
    private final ObjectMapper objectMapper;
    private final TokenDigester digester;
    private final Clock relogio;
    private final TransactionTemplate novaTransacao;

    public AuditoriaService(AuditoriaEventoRepository repositorio, ObjectMapper objectMapper,
                            TokenDigester digester, Clock relogio) {
        this(repositorio, objectMapper, digester, relogio, null);
    }

    @Autowired
    public AuditoriaService(AuditoriaEventoRepository repositorio, ObjectMapper objectMapper,
                            TokenDigester digester, Clock relogio, PlatformTransactionManager transacoes) {
        this.repositorio = repositorio;
        this.objectMapper = objectMapper;
        this.digester = digester;
        this.relogio = relogio;
        if (transacoes == null) {
            this.novaTransacao = null;
        } else {
            this.novaTransacao = new TransactionTemplate(transacoes);
            this.novaTransacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        }
    }

    // Dentro de uma transação, o evento é gravado só depois que ela termina (commit ou rollback),
    // numa transação própria. Gravar antes travava: o evento referencia um usuário que a
    // transação externa ainda não confirmou, e a chave estrangeira esperava pelo bloqueio dela.
    public void registrar(String tipo, String resultado, String contexto, Long atorUsuarioId,
                          Long sujeitoUsuarioId, String ip, Map<String, Object> detalhes) {
        if (atorUsuarioId == null && sujeitoUsuarioId == null) {
            throw new IllegalArgumentException("Auditoria exige ator ou sujeito");
        }
        AuditoriaEvento evento = new AuditoriaEvento();
        evento.preencher(relogio.instant(), tipo, resultado, contexto, atorUsuarioId, sujeitoUsuarioId,
                ip == null ? null : digester.hash(ip), serializar(detalhes));
        if (novaTransacao != null && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    gravar(evento);
                }
            });
        } else {
            gravar(evento);
        }
    }

    private void gravar(AuditoriaEvento evento) {
        if (novaTransacao == null) {
            repositorio.save(evento);
            return;
        }
        try {
            novaTransacao.executeWithoutResult(s -> repositorio.save(evento));
        } catch (RuntimeException ex) {
            // Ex.: evento de um usuário cuja criação foi desfeita. A operação principal já terminou.
            log.error("Falha ao gravar evento de auditoria tipo={}: {}", evento.getTipo(), ex.getClass().getSimpleName());
        }
    }

    private String serializar(Map<String, Object> detalhes) {
        if (detalhes == null || detalhes.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(detalhes);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Falha ao serializar detalhes de auditoria", ex);
        }
    }
}
