package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "convite_equipe")
public class ConviteEquipe {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 36, unique = true, columnDefinition = "CHAR(36)")
    private String publicId;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "papel", nullable = false, length = 32)
    private String papel;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true, columnDefinition = "CHAR(64)")
    private String tokenHash;

    @Column(name = "convidado_por_usuario_id", nullable = false)
    private Long convidadoPorUsuarioId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "aceito_em")
    private Instant aceitoEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public String getEmail() { return email; }
    public String getPapel() { return papel; }
    public String getTokenHash() { return tokenHash; }
    public Long getConvidadoPorUsuarioId() { return convidadoPorUsuarioId; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExpiraEm() { return expiraEm; }
    public Instant getAceitoEm() { return aceitoEm; }
    public Instant getRevogadoEm() { return revogadoEm; }

    public void preencher(String publicId, String email, String papel, String tokenHash,
                          Long convidadoPorUsuarioId, Instant criadoEm, Instant expiraEm) {
        this.publicId = publicId;
        this.email = email;
        this.papel = papel;
        this.tokenHash = tokenHash;
        this.convidadoPorUsuarioId = convidadoPorUsuarioId;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
    }

    public void marcarAceito(Instant agora) {
        this.aceitoEm = agora;
    }

    public void revogar(Instant agora) {
        this.revogadoEm = agora;
    }
}
