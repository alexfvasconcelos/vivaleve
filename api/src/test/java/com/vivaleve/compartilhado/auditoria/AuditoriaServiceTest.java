package com.vivaleve.compartilhado.auditoria;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuditoriaServiceTest {
    @Test
    void registraEventoComIpHashSemSegredos() {
        AuditoriaEventoRepository repositorio = mock(AuditoriaEventoRepository.class);
        TokenDigester digester = new TokenDigester();
        AuditoriaService service = new AuditoriaService(repositorio, new ObjectMapper(), digester,
                Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC));
        service.registrar("LOGIN_FALHA", AuditoriaService.FALHA, "app", null, 42L,
                "192.0.2.10", Map.of("estado", "ativa"));
        var capturado = org.mockito.ArgumentCaptor.forClass(AuditoriaEvento.class);
        verify(repositorio).save(capturado.capture());
        AuditoriaEvento evento = capturado.getValue();
        assertEquals(42L, evento.getSujeitoUsuarioId());
        assertEquals(digester.hash("192.0.2.10"), evento.getIpHash());
        assertFalse(evento.getDetalhes().contains("192.0.2.10"));
        assertThrows(IllegalArgumentException.class, () -> service.registrar("X", "sucesso", "app",
                null, null, null, Map.of()));
    }
}
