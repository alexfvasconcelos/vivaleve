package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.SessaoUsuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessaoUsuarioRepository extends JpaRepository<SessaoUsuario, Long> {
    Optional<SessaoUsuario> findBySessaoIdHash(String sessaoIdHash);
    Optional<SessaoUsuario> findByUsuarioIdAndContextoAndRevogadaEmIsNull(Long usuarioId, String contexto);
}
