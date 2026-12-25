package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "dispositivo_usuario")
public class DispositivoUsuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "rotulo", nullable = false, length = 120)
    private String rotulo;

    @Column(name = "fingerprint_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String fingerprintHash;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "visto_por_ultimo_em", nullable = false)
    private Instant vistoPorUltimoEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getRotulo() { return rotulo; }
    public String getFingerprintHash() { return fingerprintHash; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getVistoPorUltimoEm() { return vistoPorUltimoEm; }
    public Instant getRevogadoEm() { return revogadoEm; }

    public void preencher(Long usuarioId, String rotulo, String fingerprintHash, Instant agora) {
        this.usuarioId = usuarioId;
        this.rotulo = rotulo;
        this.fingerprintHash = fingerprintHash;
        this.criadoEm = agora;
        this.vistoPorUltimoEm = agora;
    }

    public void atualizarVistoPorUltimoEm(Instant agora) {
        this.vistoPorUltimoEm = agora;
    }
}
