package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.ConsentimentoVinculo;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentimentoVinculoRepository extends JpaRepository<ConsentimentoVinculo, Long> {
    Optional<ConsentimentoVinculo> findByConsentimentoId(Long consentimentoId);
}
