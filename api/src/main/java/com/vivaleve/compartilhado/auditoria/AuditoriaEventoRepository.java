package com.vivaleve.compartilhado.auditoria;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuditoriaEventoRepository extends JpaRepository<AuditoriaEvento, Long> {
    @Query("select count(a) from AuditoriaEvento a where a.tipo = :tipo")
    long contarPorTipo(String tipo);
}
