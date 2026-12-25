package com.vivaleve.comercial;

import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import org.springframework.http.HttpStatus;

// CPF exigido pelo Asaas. Validação dos dígitos verificadores; devolve só números.
public final class Cpf {
    private Cpf() {}

    public static String validar(String cpf) {
        String digitos = cpf == null ? "" : cpf.replaceAll("\\D", "");
        if (digitos.length() != 11 || digitos.chars().distinct().count() == 1
                || dv(digitos, 9) != digitos.charAt(9) - '0' || dv(digitos, 10) != digitos.charAt(10) - '0') {
            throw new RegraNegocioException("CPF_INVALIDO", "CPF invalido", HttpStatus.BAD_REQUEST);
        }
        return digitos;
    }

    private static int dv(String d, int tamanho) {
        int soma = 0;
        for (int i = 0; i < tamanho; i++) {
            soma += (d.charAt(i) - '0') * (tamanho + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }
}
