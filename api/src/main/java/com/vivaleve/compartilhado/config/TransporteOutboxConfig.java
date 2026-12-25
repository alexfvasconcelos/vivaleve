package com.vivaleve.compartilhado.config;

import com.vivaleve.compartilhado.outbox.MensagemTransporte;
import com.vivaleve.compartilhado.outbox.OutboxMensagem;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransporteOutboxConfig {
    @Bean
    @ConditionalOnMissingBean(MensagemTransporte.class)
    public MensagemTransporte transporteNaoConfigurado() {
        return (OutboxMensagem mensagem) -> {
            throw new IllegalStateException("Transporte de mensagens nao configurado");
        };
    }
}
