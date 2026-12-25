package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.ConviteEquipe;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConviteEquipeRepository extends JpaRepository<ConviteEquipe, Long> {
    Optional<ConviteEquipe> findByTokenHash(String tokenHash);
    Optional<ConviteEquipe> findByEmailAndPapelAndAceitoEmIsNullAndRevogadoEmIsNull(String email, String papel);

    @Modifying
    @Query("update ConviteEquipe c set c.aceitoEm = :agora where c.id = :id and c.aceitoEm is null and c.revogadoEm is null and c.expiraEm > :agora")
    int consumir(@Param("id") Long id, @Param("agora") Instant agora);
}
