package com.vivaleve.compartilhado.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxService {
    private final OutboxMensagemRepository repositorio;
    private final ObjectMapper objectMapper;
    private final Clock relogio;

    public OutboxService(OutboxMensagemRepository repositorio, ObjectMapper objectMapper, Clock relogio) {
        this.repositorio = repositorio;
        this.objectMapper = objectMapper;
        this.relogio = relogio;
    }

    @Transactional
    public OutboxMensagem enfileirar(String tipo, String destino, Object payload) {
        OutboxMensagem mensagem = new OutboxMensagem();
        mensagem.preencher(tipo, destino, serializar(payload), relogio.instant());
        return repositorio.save(mensagem);
    }

    private String serializar(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Falha ao serializar outbox", ex);
        }
    }
}
