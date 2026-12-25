package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.UsuarioPapel;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioPapelRepository extends JpaRepository<UsuarioPapel, Long> {
    List<UsuarioPapel> findByUsuarioId(Long usuarioId);
}
