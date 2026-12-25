package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "consentimento_vinculo")
public class ConsentimentoVinculo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consentimento_id", nullable = false, unique = true)
    private Long consentimentoId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "vinculado_em", nullable = false)
    private Instant vinculadoEm;

    public Long getId() { return id; }
    public Long getConsentimentoId() { return consentimentoId; }
    public Long getUsuarioId() { return usuarioId; }
    public Instant getVinculadoEm() { return vinculadoEm; }

    public void preencher(Long consentimentoId, Long usuarioId, Instant agora) {
        this.consentimentoId = consentimentoId;
        this.usuarioId = usuarioId;
        this.vinculadoEm = agora;
    }
}
