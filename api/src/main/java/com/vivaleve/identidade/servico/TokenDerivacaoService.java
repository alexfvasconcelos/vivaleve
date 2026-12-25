package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

@Service
public class TokenDerivacaoService {
    private final byte[] chave;
    private final TokenDigester digester;

    public TokenDerivacaoService(VivaleveProperties properties, TokenDigester digester) {
        String chaveBase64 = properties.crypto().key();
        if (chaveBase64 == null || chaveBase64.isBlank()) {
            throw new IllegalStateException("VIVALEVE_CRYPTO_KEY nao configurada");
        }
        this.chave = Base64.getDecoder().decode(chaveBase64);
        this.digester = digester;
    }

    public String gerar(String tipo, String tokenPublicId, String usuarioPublicId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(chave, "HmacSHA256"));
            byte[] bytes = mac.doFinal((tipo + ":" + tokenPublicId + ":" + usuarioPublicId).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao derivar token", ex);
        }
    }

    public String hash(String token) {
        return digester.hash(token);
    }
}
