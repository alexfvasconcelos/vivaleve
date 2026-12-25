package com.vivaleve.identidade.dominio;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DominioIdentidadeTest {
    private static final Instant AGORA = Instant.parse("2026-12-25T12:00:00Z");

    @Test
    void cicloDeVidaDaContaRespeitaAtivacaoEBloqueio() {
        Usuario usuario = new Usuario();
        usuario.preencher("public-1", "a@vivaleve.com", "hash", AGORA);
        assertEquals("pendente_ativacao", usuario.getEstado());
        usuario.ativar(AGORA);
        assertThrows(IllegalStateException.class, () -> usuario.ativar(AGORA));
        assertTrue(usuario.podeAutenticar(AGORA));

        usuario.registrarFalha(AGORA, 5, 300);
        assertEquals(1, usuario.getTentativasFalha());
        for (int i = 0; i < 4; i++) {
            usuario.registrarFalha(AGORA, 5, 300);
        }
        assertEquals("bloqueada", usuario.getEstado());
        assertFalse(usuario.podeAutenticar(AGORA));
        usuario.desbloquearSeExpirado(AGORA.plusSeconds(301));
        assertTrue(usuario.podeAutenticar(AGORA.plusSeconds(301)));
        assertEquals("ativa", usuario.getEstado());
        assertEquals(0, usuario.getTentativasFalha());
    }

    @Test
    void consentimentoExigeExatamenteUmSujeito() {
        Consentimento usuario = new Consentimento();
        assertThrows(IllegalArgumentException.class,
                () -> usuario.preencher("p1", null, null, 1L, true, AGORA, null));
        assertThrows(IllegalArgumentException.class,
                () -> usuario.preencher("p2", 1L, "hash", 1L, true, AGORA, null));
        assertDoesNotThrow(() -> usuario.preencher("p3", 1L, null, 1L, true, AGORA, null));
        Consentimento anonimo = new Consentimento();
        assertDoesNotThrow(() -> anonimo.preencher("p4", null, "hash", 1L, true, AGORA, null));
    }
}
