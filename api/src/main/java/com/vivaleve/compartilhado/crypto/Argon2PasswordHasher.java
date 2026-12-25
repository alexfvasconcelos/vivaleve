package com.vivaleve.compartilhado.crypto;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.springframework.stereotype.Component;

@Component
public class Argon2PasswordHasher {
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private final SecureRandom aleatorio = new SecureRandom();
    private final VivaleveProperties properties;

    public Argon2PasswordHasher(VivaleveProperties properties) {
        this.properties = properties;
    }

    public String gerarHash(String senha) {
        byte[] salt = new byte[SALT_BYTES];
        aleatorio.nextBytes(salt);
        byte[] hash = derivar(senha, salt);
        var p = properties.argon2();
        return "$argon2id$v=19$m=" + p.memoryKib() + ",t=" + p.iterations() + ",p=" + p.parallelism()
                + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(hash);
    }

    public boolean verificar(String senha, String hashArmazenado) {
        try {
            String[] partes = hashArmazenado.split("\\$");
            if (partes.length != 6 || !"argon2id".equals(partes[1]) || !"v=19".equals(partes[2])) {
                return false;
            }
            String[] params = partes[3].split(",");
            int memoria = Integer.parseInt(params[0].substring(2));
            int iteracoes = Integer.parseInt(params[1].substring(2));
            int paralelismo = Integer.parseInt(params[2].substring(2));
            byte[] salt = Base64.getDecoder().decode(partes[4]);
            byte[] esperado = Base64.getDecoder().decode(partes[5]);
            byte[] calculado = derivarComParametros(senha, salt, memoria, iteracoes, paralelismo, esperado.length);
            return org.bouncycastle.util.Arrays.constantTimeAreEqual(esperado, calculado);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private byte[] derivar(String senha, byte[] salt) {
        var p = properties.argon2();
        return derivarComParametros(senha, salt, p.memoryKib(), p.iterations(), p.parallelism(), HASH_BYTES);
    }

    private byte[] derivarComParametros(String senha, byte[] salt, int memoria, int iteracoes, int paralelismo, int tamanho) {
        Argon2Parameters params = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(memoria)
                .withIterations(iteracoes)
                .withParallelism(paralelismo)
                .withSalt(salt)
                .build();
        Argon2BytesGenerator gerador = new Argon2BytesGenerator();
        gerador.init(params);
        byte[] saida = new byte[tamanho];
        gerador.generateBytes(senha.getBytes(StandardCharsets.UTF_8), saida);
        return saida;
    }
}
