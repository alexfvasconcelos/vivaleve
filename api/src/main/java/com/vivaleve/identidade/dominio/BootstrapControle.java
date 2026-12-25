package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "bootstrap_controle")
public class BootstrapControle {
    @Id
    @Column(name = "id", nullable = false)
    private Long id = 1L;

    @Column(name = "executado", nullable = false)
    private boolean executado;

    @Column(name = "executado_em")
    private Instant executadoEm;

    @Column(name = "ator_usuario_id")
    private Long atorUsuarioId;

    public Long getId() { return id; }
    public boolean isExecutado() { return executado; }
    public Instant getExecutadoEm() { return executadoEm; }
    public Long getAtorUsuarioId() { return atorUsuarioId; }

    public void marcarExecutado(Long atorUsuarioId, Instant agora) {
        this.executado = true;
        this.atorUsuarioId = atorUsuarioId;
        this.executadoEm = agora;
    }
}
