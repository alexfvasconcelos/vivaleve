package com.vivaleve.compartilhado.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

@Component
public class TokenDigester {
    private static final int TOKEN_BYTES = 32;
    private final SecureRandom aleatorio = new SecureRandom();

    public String gerarToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        aleatorio.nextBytes(bytes);
        return Base64UrlSemPadding(bytes);
    }

    public String gerarCodigoNumerico(int digitos) {
        int limite = (int) Math.pow(10, digitos);
        int valor = aleatorio.nextInt(limite);
        return String.format("%0" + digitos + "d", valor);
    }

    public String hash(String valor) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao calcular hash", ex);
        }
    }

    private String Base64UrlSemPadding(byte[] bytes) {
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
