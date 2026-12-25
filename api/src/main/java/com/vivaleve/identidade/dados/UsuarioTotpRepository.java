package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.UsuarioTotp;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioTotpRepository extends JpaRepository<UsuarioTotp, Long> {
    Optional<UsuarioTotp> findByUsuarioId(Long usuarioId);

    @Modifying
    @Query("update UsuarioTotp t set t.ultimoPasso = :passo where t.id = :id and (t.ultimoPasso is null or t.ultimoPasso < :passo)")
    int atualizarPassoAtomicamente(@Param("id") Long id, @Param("passo") long passo);
}
