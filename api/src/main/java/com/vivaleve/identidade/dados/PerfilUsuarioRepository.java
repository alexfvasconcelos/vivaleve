package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.PerfilUsuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PerfilUsuarioRepository extends JpaRepository<PerfilUsuario, Long> {
    Optional<PerfilUsuario> findByUsuarioId(Long usuarioId);
}
