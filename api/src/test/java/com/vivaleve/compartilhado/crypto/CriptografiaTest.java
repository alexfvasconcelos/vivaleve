package com.vivaleve.compartilhado.crypto;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CriptografiaTest {
    private static VivaleveProperties properties() {
        String chave = Base64.getEncoder().encodeToString("01234567890123456789012345678901".getBytes());
        var crypto = new VivaleveProperties.Crypto(chave, "v1");
        var argon2 = new VivaleveProperties.Argon2(8192, 2, 1);
        return new VivaleveProperties(null, null, crypto, argon2, null, null);
    }

    @Test
    void argon2idGeraHashVerificavelERejeitaSenhaErrada() {
        Argon2PasswordHasher hasher = new Argon2PasswordHasher(properties());
        String hash = hasher.gerarHash("SenhaLongaESegura123!");
        assertTrue(hash.startsWith("$argon2id$v=19$"));
        assertTrue(hasher.verificar("SenhaLongaESegura123!", hash));
        assertFalse(hasher.verificar("SenhaErrada123456!", hash));
        assertFalse(hasher.verificar("SenhaLongaESegura123!", "invalido"));
        assertNotEquals(hash, hasher.gerarHash("SenhaLongaESegura123!"));
    }

    @Test
    void aesGcmCifraComAadERejeitaContextoDiferente() {
        AesGcmCipher cipher = new AesGcmCipher(properties());
        byte[] cifrado = cipher.cifrar("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", "usuario_totp", "segredo");
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
                cipher.decifrar(cifrado, "usuario_totp", "segredo"));
        assertThrows(IllegalStateException.class,
                () -> cipher.decifrar(cifrado, "usuario_totp", "outro_campo"));
        cifrado[4] ^= 0x01;
        assertThrows(IllegalStateException.class,
                () -> cipher.decifrar(cifrado, "usuario_totp", "segredo"));
    }

    @Test
    void totpSegueRfc6238EBloqueiaReplay() {
        Totp totp = new Totp();
        String segredo = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        assertEquals("287082", totp.calcularCodigo(segredo, 1));
        Instant instante = Instant.ofEpochSecond(59);
        assertTrue(totp.validar(segredo, "287082", instante, null));
        assertFalse(totp.validar(segredo, "287082", instante, 1L));
        assertEquals(32, totp.gerarSegredoBase32().length());
    }

    @Test
    void tokensSaoAleatoriosEHashesDeterministicos() {
        TokenDigester digester = new TokenDigester();
        String a = digester.gerarToken();
        String b = digester.gerarToken();
        assertNotEquals(a, b);
        assertEquals(digester.hash(a), digester.hash(a));
        assertNotEquals(a, digester.hash(a));
        assertEquals(64, digester.hash(a).length());
        assertTrue(digester.gerarCodigoNumerico(6).matches("\\d{6}"));
    }
}
