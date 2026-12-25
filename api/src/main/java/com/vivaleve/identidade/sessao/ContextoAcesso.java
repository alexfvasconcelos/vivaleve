package com.vivaleve.identidade.sessao;

public enum ContextoAcesso {
    APP("app", "__Host-VivaApp"),
    PAINEL("painel", "__Host-VivaPainel");

    private final String valor;
    private final String cookie;

    ContextoAcesso(String valor, String cookie) {
        this.valor = valor;
        this.cookie = cookie;
    }

    public String valor() {
        return valor;
    }

    public String cookie() {
        return cookie;
    }

    public static ContextoAcesso paraCaminho(String caminho) {
        String normalizado = caminho == null ? "/" : caminho;
        if (normalizado.equals("/painel") || normalizado.startsWith("/painel/")) {
            return PAINEL;
        }
        return APP;
    }

    public static ContextoAcesso paraValor(String valor) {
        for (ContextoAcesso contexto : values()) {
            if (contexto.valor.equals(valor)) {
                return contexto;
            }
        }
        return null;
    }
}
