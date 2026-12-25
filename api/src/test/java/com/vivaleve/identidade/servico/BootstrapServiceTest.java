package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.BootstrapControleRepository;
import com.vivaleve.identidade.dominio.BootstrapControle;
import com.vivaleve.identidade.dominio.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BootstrapServiceTest {
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void bootstrapSemConfiguracaoFalhaFechado() {
        BootstrapControleRepository controle = mock(BootstrapControleRepository.class);
        TokenDigester digester = new TokenDigester();
        var properties = new VivaleveProperties(null,
                new VivaleveProperties.Bootstrap(""), null, null, null, null);
        BootstrapService service = new BootstrapService(controle, properties, digester,
                mock(EquipeService.class), mock(AuditoriaService.class), RELOGIO);
        assertThrows(RegraNegocioException.class,
                () -> service.executar("qualquer", "admin@vivaleve.com", "Admin", "SenhaLonga123456!", "127.0.0.1"));
        verifyNoInteractions(controle);
    }

    @Test
    void bootstrapJaExecutadoEhRejeitado() {
        BootstrapControleRepository controle = mock(BootstrapControleRepository.class);
        TokenDigester digester = new TokenDigester();
        BootstrapControle registro = new BootstrapControle();
        registro.marcarExecutado(1L, RELOGIO.instant());
        when(controle.buscarParaAtualizar()).thenReturn(registro);
        var properties = new VivaleveProperties(null,
                new VivaleveProperties.Bootstrap(digester.hash("token-secreto")), null, null, null, null);
        BootstrapService service = new BootstrapService(controle, properties, digester,
                mock(EquipeService.class), mock(AuditoriaService.class), RELOGIO);
        var ex = assertThrows(RegraNegocioException.class,
                () -> service.executar("token-secreto", "admin@vivaleve.com", "Admin", "SenhaLonga123456!", "127.0.0.1"));
        assertEquals("BOOTSTRAP_CONCLUIDO", ex.codigo());
    }

    @Test
    void validacaoDeSenhaExigePoliticaMinima() {
        assertThrows(RegraNegocioException.class, () -> ValidacaoIdentidade.validarSenha("curta"));
        assertEquals("usuario@vivaleve.com", ValidacaoIdentidade.normalizarEmail("  USUARIO@Vivaleve.com "));
    }
}
