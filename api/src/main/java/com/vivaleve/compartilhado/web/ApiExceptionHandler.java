package com.vivaleve.compartilhado.web;

import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    public record ErroApi(String codigo, String mensagem, Instant timestamp) {}

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<ErroApi> regraNegocio(RegraNegocioException ex) {
        return ResponseEntity.status(ex.status()).body(new ErroApi(ex.codigo(), ex.getMessage(), Instant.now()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErroApi> argumentoInvalido(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new ErroApi("DADOS_INVALIDOS", "Dados invalidos", Instant.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroApi> inesperado(Exception ex) {
        LOG.error("Erro inesperado: {} em {}", ex.getClass().getName(),
                ex.getStackTrace().length > 0 ? ex.getStackTrace()[0] : "desconhecido");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErroApi("ERRO_INTERNO", "Nao foi possivel concluir a operacao", Instant.now()));
    }

    public static class RegraNegocioException extends RuntimeException {
        private final String codigo;
        private final HttpStatus status;

        public RegraNegocioException(String codigo, String mensagem, HttpStatus status) {
            super(mensagem);
            this.codigo = codigo;
            this.status = status;
        }

        public String codigo() {
            return codigo;
        }

        public HttpStatus status() {
            return status;
        }
    }

    public static Map<String, Object> detalhesSeguros(String... pares) {
        java.util.LinkedHashMap<String, Object> mapa = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }
}
