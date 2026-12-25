package com.vivaleve.compartilhado.outbox;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxMensagemRepository extends JpaRepository<OutboxMensagem, Long> {
    @Query("select o from OutboxMensagem o where o.status <> 'enviada' and o.proximaTentativaEm <= :agora order by o.id")
    List<OutboxMensagem> pendentes(Instant agora);
}
