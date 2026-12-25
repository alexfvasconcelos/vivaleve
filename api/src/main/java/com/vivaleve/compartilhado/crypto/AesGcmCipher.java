package com.vivaleve.compartilhado.crypto;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class AesGcmCipher {
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String FORMATO = "V1";
    private final SecureRandom aleatorio = new SecureRandom();
    private final byte[] chave;
    private final String versaoChave;

    public AesGcmCipher(VivaleveProperties properties) {
        String chaveBase64 = properties.crypto().key();
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            throw new IllegalStateException("VIVALEVE_CRYPTO_KEY nao configurada");
        }
        byte[] decodificada = Base64.getDecoder().decode(chaveBase64);
        if (decodificada.length != 32) {
            throw new IllegalStateException("VIVALEVE_CRYPTO_KEY deve ter 32 bytes em Base64");
        }
        this.chave = decodificada;
        this.versaoChave = properties.crypto().keyVersion();
    }

    public byte[] cifrar(String textoClaro, String contexto, String campo) {
        byte[] nonce = new byte[NONCE_BYTES];
        aleatorio.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(chave, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(contexto, campo));
            byte[] cifrado = cipher.doFinal(textoClaro.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(2 + nonce.length + cifrado.length)
                    .put(FORMATO.getBytes(StandardCharsets.US_ASCII))
                    .put(nonce)
                    .put(cifrado)
                    .array();
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao cifrar campo", ex);
        }
    }

    public String decifrar(byte[] bytes, String contexto, String campo) {
        if (bytes == null || bytes.length < 2 + NONCE_BYTES + 16
                || !FORMATO.equals(new String(bytes, 0, 2, StandardCharsets.US_ASCII))) {
            throw new IllegalStateException("Registro cifrado invalido");
        }
        byte[] nonce = new byte[NONCE_BYTES];
        System.arraycopy(bytes, 2, nonce, 0, NONCE_BYTES);
        byte[] cifrado = new byte[bytes.length - 2 - NONCE_BYTES];
        System.arraycopy(bytes, 2 + NONCE_BYTES, cifrado, 0, cifrado.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(chave, "AES"),
                    new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(aad(contexto, campo));
            return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao decifrar campo", ex);
        }
    }

    public String versaoChave() {
        return versaoChave;
    }

    private byte[] aad(String contexto, String campo) {
        return ("vivaleve:" + contexto + ":" + campo + ":" + versaoChave).getBytes(StandardCharsets.UTF_8);
    }
}
