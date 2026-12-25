package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.DispositivoUsuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DispositivoUsuarioRepository extends JpaRepository<DispositivoUsuario, Long> {
    Optional<DispositivoUsuario> findByUsuarioIdAndFingerprintHashAndRevogadoEmIsNull(Long usuarioId, String fingerprintHash);
}
