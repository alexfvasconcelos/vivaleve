package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "consentimento")
public class Consentimento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 36, unique = true, columnDefinition = "CHAR(36)")
    private String publicId;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "sessao_anonima_id_hash", length = 64, columnDefinition = "CHAR(64)")
    private String sessaoAnonimaIdHash;

    @Column(name = "consentimento_texto_id", nullable = false)
    private Long consentimentoTextoId;

    @Column(name = "aceito", nullable = false)
    private boolean aceito;

    @Column(name = "registrado_em", nullable = false)
    private Instant registradoEm;

    @Column(name = "ip_hash", length = 64, columnDefinition = "CHAR(64)")
    private String ipHash;

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public Long getUsuarioId() { return usuarioId; }
    public String getSessaoAnonimaIdHash() { return sessaoAnonimaIdHash; }
    public Long getConsentimentoTextoId() { return consentimentoTextoId; }
    public boolean isAceito() { return aceito; }
    public Instant getRegistradoEm() { return registradoEm; }
    public String getIpHash() { return ipHash; }

    public void preencher(String publicId, Long usuarioId, String sessaoAnonimaIdHash,
                          Long consentimentoTextoId, boolean aceito, Instant registradoEm, String ipHash) {
        if ((usuarioId == null) == (sessaoAnonimaIdHash == null)) {
            throw new IllegalArgumentException("Consentimento exige exatamente um sujeito");
        }
        this.publicId = publicId;
        this.usuarioId = usuarioId;
        this.sessaoAnonimaIdHash = sessaoAnonimaIdHash;
        this.consentimentoTextoId = consentimentoTextoId;
        this.aceito = aceito;
        this.registradoEm = registradoEm;
        this.ipHash = ipHash;
    }
}
