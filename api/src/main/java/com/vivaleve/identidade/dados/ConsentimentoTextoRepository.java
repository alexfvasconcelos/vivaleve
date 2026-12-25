package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.ConsentimentoTexto;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentimentoTextoRepository extends JpaRepository<ConsentimentoTexto, Long> {
    List<ConsentimentoTexto> findByCodigoOrderByVersaoDesc(String codigo);
    Optional<ConsentimentoTexto> findFirstByCodigoOrderByVersaoDesc(String codigo);
}
