package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "codigo_recuperacao_2fa")
public class CodigoRecuperacao2fa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "codigo_hash", nullable = false, length = 64, unique = true, columnDefinition = "CHAR(64)")
    private String codigoHash;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getCodigoHash() { return codigoHash; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getUsadoEm() { return usadoEm; }

    public void preencher(Long usuarioId, String codigoHash, Instant agora) {
        this.usuarioId = usuarioId;
        this.codigoHash = codigoHash;
        this.criadoEm = agora;
    }

    public void marcarUsado(Instant agora) {
        this.usadoEm = agora;
    }
}
