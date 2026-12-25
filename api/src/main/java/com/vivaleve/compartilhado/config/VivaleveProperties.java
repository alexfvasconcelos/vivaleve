package com.vivaleve.compartilhado.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vivaleve")
public record VivaleveProperties(
        Sessao sessao,
        Bootstrap bootstrap,
        Crypto crypto,
        Argon2 argon2,
        Outbox outbox,
        Origem origem
) {
    public record Sessao(boolean secure, String sameSite, String cookieApp, String cookiePainel, long maxAgeSeconds) {}
    public record Bootstrap(String tokenHash) {}
    public record Crypto(String key, String keyVersion) {}
    public record Argon2(int memoryKib, int iterations, int parallelism) {}
    public record Outbox(boolean habilitado, long intervaloMs) {}
    public record Origem(String app, String painel) {}
}
