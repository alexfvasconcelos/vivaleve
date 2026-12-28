package com.vivaleve.identidade.servico;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.crypto.Argon2PasswordHasher;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Direitos do titular (LGPD art. 18, CHG-045): cópia dos dados e exclusão da conta pelo próprio assinante.
// Na exclusão, apagam-se perfil, medições, diário e planos; ficam só os registros que a lei obriga a guardar
// (assinatura e pagamentos, para fins fiscais, e os consentimentos, como prova), sem nome nem e-mail.
@Service
public class DireitosTitularService {
    private final JdbcTemplate jdbc;
    private final AesGcmCipher cifra;
    private final ObjectMapper json;
    private final Argon2PasswordHasher senhas;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public DireitosTitularService(JdbcTemplate jdbc, AesGcmCipher cifra, ObjectMapper json,
                                  Argon2PasswordHasher senhas, AuditoriaService auditoria, Clock relogio) {
        this.jdbc = jdbc;
        this.cifra = cifra;
        this.json = json;
        this.senhas = senhas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public Map<String, Object> exportar(Long usuarioId, String ip) {
        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("geradoEm", Instant.now(relogio).toString());
        saida.put("conta", jdbc.queryForMap("""
                SELECT u.email, pu.nome, u.criado_em AS criadoEm, u.ativado_em AS ativadoEm
                FROM usuario u LEFT JOIN perfil_usuario pu ON pu.usuario_id = u.id WHERE u.id = ?
                """, usuarioId));
        List<byte[]> perfil = jdbc.queryForList(
                "SELECT respostas_cifradas FROM perfil_nutricional WHERE usuario_id = ?", byte[].class, usuarioId);
        saida.put("perfilNutricional", perfil.isEmpty() ? null
                : ler(cifra.decifrar(perfil.get(0), "perfil_nutricional", "usuario:" + usuarioId)));
        saida.put("registros", jdbc.query("""
                SELECT public_id, tipo, data, dados_cifrados FROM registro_saude WHERE usuario_id = ? ORDER BY data, tipo
                """, (rs, i) -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("tipo", rs.getString(2));
            r.put("data", rs.getString(3));
            r.put("dados", ler(cifra.decifrar(rs.getBytes(4), "registro_saude", rs.getString(1))));
            return r;
        }, usuarioId));
        saida.put("planos", jdbc.query("""
                SELECT public_id, gerado_em, estado, snapshot_cifrado FROM plano_alimentar WHERE usuario_id = ? ORDER BY gerado_em
                """, (rs, i) -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("geradoEm", rs.getString(2));
            r.put("estado", rs.getString(3));
            r.put("plano", ler(cifra.decifrar(rs.getBytes(4), "plano_alimentar", rs.getString(1))));
            return r;
        }, usuarioId));
        saida.put("assinaturas", jdbc.queryForList("""
                SELECT plano_codigo AS plano, meses, preco_centavos AS precoCentavos, estado, criado_em AS criadaEm,
                       ativada_em AS ativadaEm, cancelada_em AS canceladaEm, acesso_ate AS acessoAte
                FROM assinatura WHERE usuario_id = ? ORDER BY criado_em
                """, usuarioId));
        saida.put("consentimentos", jdbc.queryForList("""
                SELECT ct.codigo, ct.versao, c.aceito, c.registrado_em AS registradoEm
                FROM consentimento c JOIN consentimento_texto ct ON ct.id = c.consentimento_texto_id
                WHERE c.usuario_id = ? OR c.id IN (SELECT consentimento_id FROM consentimento_vinculo WHERE usuario_id = ?)
                ORDER BY c.registrado_em
                """, usuarioId, usuarioId));
        auditoria.registrar("DADOS_EXPORTADOS", AuditoriaService.SUCESSO, "app", usuarioId, usuarioId, ip, Map.of());
        return saida;
    }

    @Transactional
    public void excluir(Long usuarioId, String senha, String ip) {
        Map<String, Object> u = jdbc.queryForMap("SELECT public_id, senha_hash FROM usuario WHERE id = ?", usuarioId);
        if (senha == null || u.get("senha_hash") == null || !senhas.verificar(senha, (String) u.get("senha_hash"))) {
            throw new RegraNegocioException("SENHA_INVALIDA", "Senha incorreta", HttpStatus.BAD_REQUEST);
        }
        Integer ativas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM assinatura WHERE usuario_id = ? AND estado = 'ativa'", Integer.class, usuarioId);
        if (ativas != null && ativas > 0) {
            throw new RegraNegocioException("ASSINATURA_ATIVA",
                    "Cancele a assinatura antes de excluir a conta, para não haver novas cobranças.", HttpStatus.CONFLICT);
        }
        Timestamp agora = Timestamp.from(relogio.instant());
        jdbc.update("DELETE FROM registro_saude WHERE usuario_id = ?", usuarioId);
        jdbc.update("DELETE FROM plano_alimentar WHERE usuario_id = ?", usuarioId);
        jdbc.update("DELETE FROM perfil_nutricional WHERE usuario_id = ?", usuarioId);
        jdbc.update("DELETE FROM token_conta WHERE usuario_id = ?", usuarioId);
        jdbc.update("UPDATE sessao_usuario SET revogada_em = ? WHERE usuario_id = ? AND revogada_em IS NULL", agora, usuarioId);
        // A assinatura fica como registro fiscal: nome e e-mail trocados por textos genéricos (as colunas são
        // obrigatórias); o CPF segue cifrado pela obrigação fiscal. O índice do e-mail deixa de achar a pessoa.
        String publicId = (String) u.get("public_id");
        for (Map<String, Object> a : jdbc.queryForList("SELECT id, public_id FROM assinatura WHERE usuario_id = ?", usuarioId)) {
            String ap = (String) a.get("public_id");
            jdbc.update("""
                    UPDATE assinatura SET nome_cifrado = ?, email_cifrado = ?, email_indice = ?, atualizado_em = ? WHERE id = ?
                    """, cifra.cifrar("Conta excluída", "assinatura", ap + ":nome"),
                    cifra.cifrar("excluido@conta-excluida.invalid", "assinatura", ap + ":email"),
                    String.format("%064d", 0), agora, a.get("id"));
        }
        jdbc.update("UPDATE perfil_usuario SET nome = 'Conta excluída', atualizado_em = ? WHERE usuario_id = ?", agora, usuarioId);
        jdbc.update("""
                UPDATE usuario SET email = ?, senha_hash = '!', estado = 'encerrada', encerrado_em = ?, atualizado_em = ?
                WHERE id = ?
                """, "excluido-" + publicId + "@conta-excluida.invalid", agora, agora, usuarioId);
        auditoria.registrar("CONTA_EXCLUIDA", AuditoriaService.SUCESSO, "app", usuarioId, usuarioId, ip, Map.of());
    }

    private Object ler(String texto) {
        try {
            return json.readValue(texto, Object.class);
        } catch (Exception e) {
            return texto;
        }
    }
}
