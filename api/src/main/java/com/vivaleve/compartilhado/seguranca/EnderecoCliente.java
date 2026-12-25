package com.vivaleve.compartilhado.seguranca;

import jakarta.servlet.http.HttpServletRequest;

public final class EnderecoCliente {
    private EnderecoCliente() {}

    public static String obter(HttpServletRequest request) {
        String remoto = request.getRemoteAddr();
        return remoto == null ? "desconhecido" : remoto;
    }

    public static String agente(HttpServletRequest request) {
        String agente = request.getHeader("User-Agent");
        return agente == null ? "desconhecido" : agente;
    }
}
