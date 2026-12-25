package com.vivaleve.comercial;

import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutRegrasTest {
    @Test
    void cpfValidaDigitosVerificadores() {
        assertEquals("52998224725", Cpf.validar("529.982.247-25"));
        assertThrows(RegraNegocioException.class, () -> Cpf.validar("529.982.247-24"));
        assertThrows(RegraNegocioException.class, () -> Cpf.validar("111.111.111-11"));
        assertThrows(RegraNegocioException.class, () -> Cpf.validar("123"));
        assertThrows(RegraNegocioException.class, () -> Cpf.validar(null));
    }

    @Test
    void statusDoProvedorViramEstadosInternos() {
        assertEquals("confirmado", CheckoutService.estadoInterno("RECEIVED"));
        assertEquals("confirmado", CheckoutService.estadoInterno("CONFIRMED"));
        assertEquals("confirmado", CheckoutService.estadoInterno("RECEIVED_IN_CASH"));
        assertEquals("pendente", CheckoutService.estadoInterno("PENDING"));
        assertEquals("vencido", CheckoutService.estadoInterno("OVERDUE"));
        assertEquals("estornado", CheckoutService.estadoInterno("REFUNDED"));
        assertEquals("estornado", CheckoutService.estadoInterno("CHARGEBACK_REQUESTED"));
        assertEquals("cancelado", CheckoutService.estadoInterno("DELETED"));
        assertNull(CheckoutService.estadoInterno("STATUS_NOVO_DESCONHECIDO"));
    }

    @Test
    void cicloDeCobrancaPorPeriodo() {
        assertEquals("MONTHLY", CheckoutService.ciclo(1));
        assertEquals("QUARTERLY", CheckoutService.ciclo(3));
        assertEquals("YEARLY", CheckoutService.ciclo(12));
        assertThrows(IllegalArgumentException.class, () -> CheckoutService.ciclo(2));
    }
}
