package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.TokenConta;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TokenContaRepository extends JpaRepository<TokenConta, Long> {
    Optional<TokenConta> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update TokenConta t set t.usadoEm = :agora where t.id = :id and t.usadoEm is null and t.expiraEm > :agora")
    int consumir(@Param("id") Long id, @Param("agora") Instant agora);
}
