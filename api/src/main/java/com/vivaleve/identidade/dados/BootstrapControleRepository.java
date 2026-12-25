package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.BootstrapControle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface BootstrapControleRepository extends JpaRepository<BootstrapControle, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select b from BootstrapControle b where b.id = 1")
    BootstrapControle buscarParaAtualizar();
}
