package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "token_conta")
public class TokenConta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 36, unique = true, columnDefinition = "CHAR(36)")
    private String publicId;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "tipo", nullable = false, length = 40)
    private String tipo;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true, columnDefinition = "CHAR(64)")
    private String tokenHash;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "ip_hash", length = 64, columnDefinition = "CHAR(64)")
    private String ipHash;

    @Column(name = "user_agent_hash", length = 64, columnDefinition = "CHAR(64)")
    private String userAgentHash;

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public Long getUsuarioId() { return usuarioId; }
    public String getTipo() { return tipo; }
    public String getTokenHash() { return tokenHash; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExpiraEm() { return expiraEm; }
    public Instant getUsadoEm() { return usadoEm; }
    public String getIpHash() { return ipHash; }
    public String getUserAgentHash() { return userAgentHash; }

    public void preencher(String publicId, Long usuarioId, String tipo, String tokenHash, Instant criadoEm,
                          Instant expiraEm, String ipHash, String userAgentHash) {
        this.publicId = publicId;
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.tokenHash = tokenHash;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
        this.ipHash = ipHash;
        this.userAgentHash = userAgentHash;
    }

    public void marcarUsado(Instant agora) {
        this.usadoEm = agora;
    }
}
