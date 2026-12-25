package com.vivaleve.compartilhado.outbox;

public interface MensagemTransporte {
    void enviar(OutboxMensagem mensagem);
}
