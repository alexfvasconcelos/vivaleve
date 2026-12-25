package com.vivaleve.compartilhado.crypto;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class Totp {
    private static final String ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int PERIODO_SEGUNDOS = 30;
    private static final int DIGITOS = 6;
    private final SecureRandom aleatorio = new SecureRandom();

    public String gerarSegredoBase32() {
        byte[] bytes = new byte[20];
        aleatorio.nextBytes(bytes);
        StringBuilder saida = new StringBuilder();
        int buffer = 0;
        int bitsRestantes = 0;
        for (byte b : bytes) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsRestantes += 8;
            while (bitsRestantes >= 5) {
                bitsRestantes -= 5;
                saida.append(ALFABETO.charAt((buffer >>> bitsRestantes) & 0x1F));
            }
        }
        if (bitsRestantes > 0) {
            saida.append(ALFABETO.charAt((buffer << (5 - bitsRestantes)) & 0x1F));
        }
        return saida.toString();
    }

    public long passoAtual(Instant agora) {
        return agora.getEpochSecond() / PERIODO_SEGUNDOS;
    }

    public boolean validar(String segredoBase32, String codigo, Instant agora, Long ultimoPasso) {
        if (codigo == null || !codigo.matches("\\d{" + DIGITOS + "}")) {
            return false;
        }
        long passo = passoAtual(agora);
        for (long candidato : new long[]{passo - 1, passo, passo + 1}) {
            if (ultimoPasso != null && candidato <= ultimoPasso) {
                return false;
            }
            if (constantTimeEquals(codigo, calcularCodigo(segredoBase32, candidato))) {
                return true;
            }
        }
        return false;
    }

    public String calcularCodigo(String segredoBase32, long passo) {
        try {
            byte[] chave = decodificarBase32(segredoBase32);
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(chave, "HmacSHA1"));
            byte[] mensagem = new byte[8];
            for (int i = 7; i >= 0; i--) {
                mensagem[i] = (byte) (passo & 0xFF);
                passo >>>= 8;
            }
            byte[] hash = mac.doFinal(mensagem);
            int offset = hash[hash.length - 1] & 0x0F;
            int binario = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            return String.format("%06d", binario % 1_000_000);
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao calcular TOTP", ex);
        }
    }

    public String uriProvisionamento(String emissor, String conta, String segredoBase32) {
        return "otpauth://totp/" + emissor + ":" + conta + "?secret=" + segredoBase32
                + "&issuer=" + emissor + "&algorithm=SHA1&digits=6&period=30";
    }

    private byte[] decodificarBase32(String valor) {
        String limpo = valor.toUpperCase().replace("=", "").replaceAll("\\s", "");
        java.io.ByteArrayOutputStream saida = new java.io.ByteArrayOutputStream();
        int buffer = 0;
        int bitsRestantes = 0;
        for (char c : limpo.toCharArray()) {
            int indice = ALFABETO.indexOf(c);
            if (indice < 0) {
                throw new IllegalArgumentException("Segredo Base32 invalido");
            }
            buffer = (buffer << 5) | indice;
            bitsRestantes += 5;
            if (bitsRestantes >= 8) {
                bitsRestantes -= 8;
                saida.write((buffer >>> bitsRestantes) & 0xFF);
            }
        }
        return saida.toByteArray();
    }

    private boolean constantTimeEquals(String a, String b) {
        return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
