package com.vivaleve.compartilhado.outbox;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxDispatcher {
    private static final Logger LOG = LoggerFactory.getLogger(OutboxDispatcher.class);
    private static final int MAX_TENTATIVAS = 8;

    private final OutboxMensagemRepository repositorio;
    private final MensagemTransporte transporte;
    private final VivaleveProperties properties;
    private final Clock relogio;

    public OutboxDispatcher(OutboxMensagemRepository repositorio, MensagemTransporte transporte,
                            VivaleveProperties properties, Clock relogio) {
        this.repositorio = repositorio;
        this.transporte = transporte;
        this.properties = properties;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${vivaleve.outbox.intervalo-ms:30000}")
    @Transactional
    public void processar() {
        if (!properties.outbox().habilitado()) {
            return;
        }
        Instant agora = relogio.instant();
        for (OutboxMensagem mensagem : repositorio.pendentes(agora)) {
            if (mensagem.getTentativas() >= MAX_TENTATIVAS) {
                continue;
            }
            try {
                transporte.enviar(mensagem);
                mensagem.marcarEnviada(relogio.instant());
            } catch (RuntimeException ex) {
                long esperaMinutos = 1L << Math.min(mensagem.getTentativas(), 5);
                mensagem.registrarFalha(ex.getClass().getSimpleName(), agora.plus(esperaMinutos, ChronoUnit.MINUTES));
                LOG.warn("Outbox id={} falhou na tentativa={}", mensagem.getId(), mensagem.getTentativas());
            }
        }
    }
}
