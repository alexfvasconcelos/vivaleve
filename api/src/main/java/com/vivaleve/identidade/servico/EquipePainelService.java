package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Tela "Equipe" do painel (CHG-045): membros com papel de equipe e convites pendentes.
// Sem e-mail configurado, o admin copia o link do convite e envia por outro canal.
@Service
public class EquipePainelService {
    private final JdbcTemplate jdbc;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public EquipePainelService(JdbcTemplate jdbc, AuditoriaService auditoria, Clock relogio) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public Map<String, Object> listar() {
        List<Map<String, Object>> membros = jdbc.queryForList("""
                SELECT u.public_id AS publicId, u.email, pu.nome, u.estado, up.papel,
                       EXISTS (SELECT 1 FROM usuario_totp t WHERE t.usuario_id = u.id
                               AND t.ativado_em IS NOT NULL AND t.revogado_em IS NULL) AS doisFatores
                FROM usuario u
                JOIN usuario_papel up ON up.usuario_id = u.id AND up.papel IN ('admin', 'nutricionista')
                LEFT JOIN perfil_usuario pu ON pu.usuario_id = u.id
                ORDER BY up.papel, u.email
                """);
        List<Map<String, Object>> convites = jdbc.queryForList("""
                SELECT public_id AS publicId, email, papel, criado_em AS criadoEm, expira_em AS expiraEm
                FROM convite_equipe
                WHERE aceito_em IS NULL AND revogado_em IS NULL AND expira_em > ?
                ORDER BY criado_em DESC
                """, Timestamp.from(relogio.instant()));
        return Map.of("membros", membros, "convites", convites);
    }

    @Transactional
    public void revogarConvite(String publicId, Long adminId, String ip) {
        int linhas = jdbc.update("""
                UPDATE convite_equipe SET revogado_em = ?
                WHERE public_id = ? AND aceito_em IS NULL AND revogado_em IS NULL
                """, Timestamp.from(relogio.instant()), publicId);
        if (linhas == 0) {
            throw new RegraNegocioException("CONVITE_INVALIDO", "Convite nao encontrado", HttpStatus.NOT_FOUND);
        }
        auditoria.registrar("CONVITE_REVOGADO", AuditoriaService.SUCESSO, "painel", adminId, null, ip,
                Map.of("convitePublicId", publicId));
    }
}
