package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.CodigoRecuperacao2fa;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CodigoRecuperacao2faRepository extends JpaRepository<CodigoRecuperacao2fa, Long> {
    Optional<CodigoRecuperacao2fa> findByCodigoHash(String codigoHash);

    @Modifying
    @Query("update CodigoRecuperacao2fa c set c.usadoEm = :agora where c.id = :id and c.usadoEm is null")
    int consumir(@Param("id") Long id, @Param("agora") java.time.Instant agora);
}
