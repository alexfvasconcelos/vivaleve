package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "usuario_papel")
public class UsuarioPapel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "papel", nullable = false, length = 32)
    private String papel;

    @Column(name = "atribuido_por_usuario_id")
    private Long atribuidoPorUsuarioId;

    @Column(name = "atribuido_em", nullable = false)
    private Instant atribuidoEm;

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getPapel() { return papel; }
    public Long getAtribuidoPorUsuarioId() { return atribuidoPorUsuarioId; }
    public Instant getAtribuidoEm() { return atribuidoEm; }

    public void preencher(Long usuarioId, String papel, Long atribuidoPorUsuarioId, Instant agora) {
        this.usuarioId = usuarioId;
        this.papel = papel;
        this.atribuidoPorUsuarioId = atribuidoPorUsuarioId;
        this.atribuidoEm = agora;
    }
}
