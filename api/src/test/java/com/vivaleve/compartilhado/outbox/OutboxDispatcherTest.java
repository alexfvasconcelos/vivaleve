package com.vivaleve.compartilhado.outbox;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OutboxDispatcherTest {
    private static final Instant AGORA = Instant.parse("2026-12-25T12:00:00Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneOffset.UTC);

    @Test
    void falhaGeraRetentativaComBackoffESucessoMarcaEnviada() {
        OutboxMensagemRepository repositorio = mock(OutboxMensagemRepository.class);
        MensagemTransporte transporte = mock(MensagemTransporte.class);
        var properties = new VivaleveProperties(null, null, null, null,
                new VivaleveProperties.Outbox(true, 30000), null);
        OutboxMensagem mensagem = new OutboxMensagem();
        mensagem.preencher("ativacao_conta", "membro@vivaleve.com", "{\"tokenPublicId\":\"abc\"}", AGORA);
        when(repositorio.pendentes(AGORA)).thenReturn(List.of(mensagem));
        doThrow(new IllegalStateException("SMTP indisponivel")).when(transporte).enviar(any());

        OutboxDispatcher dispatcher = new OutboxDispatcher(repositorio, transporte, properties, RELOGIO);
        dispatcher.processar();
        assertEquals("falha", mensagem.getStatus());
        assertEquals(1, mensagem.getTentativas());
        assertEquals(AGORA.plusSeconds(60), mensagem.getProximaTentativaEm());
        assertEquals("IllegalStateException", mensagem.getUltimoErro());

        reset(transporte);
        when(repositorio.pendentes(AGORA)).thenReturn(List.of(mensagem));
        dispatcher.processar();
        assertEquals("enviada", mensagem.getStatus());
        assertEquals(AGORA, mensagem.getEnviadoEm());
        assertNull(mensagem.getUltimoErro());
    }

    @Test
    void outboxDesabilitadoNaoDisparaTransporte() {
        OutboxMensagemRepository repositorio = mock(OutboxMensagemRepository.class);
        MensagemTransporte transporte = mock(MensagemTransporte.class);
        var properties = new VivaleveProperties(null, null, null, null,
                new VivaleveProperties.Outbox(false, 30000), null);
        new OutboxDispatcher(repositorio, transporte, properties, RELOGIO).processar();
        verifyNoInteractions(repositorio, transporte);
    }
}
