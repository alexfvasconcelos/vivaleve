package com.vivaleve.identidade.dados;

import com.vivaleve.identidade.dominio.Consentimento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentimentoRepository extends JpaRepository<Consentimento, Long> {
    Optional<Consentimento> findByPublicId(String publicId);
    List<Consentimento> findByUsuarioIdOrderByRegistradoEmDesc(Long usuarioId);
    List<Consentimento> findBySessaoAnonimaIdHashOrderByRegistradoEmDesc(String sessaoAnonimaIdHash);
}
