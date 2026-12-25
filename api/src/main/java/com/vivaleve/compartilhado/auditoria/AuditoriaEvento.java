package com.vivaleve.compartilhado.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "auditoria_evento")
public class AuditoriaEvento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ocorrido_em", nullable = false)
    private Instant ocorridoEm;

    @Column(name = "tipo", nullable = false, length = 100)
    private String tipo;

    @Column(name = "resultado", nullable = false, length = 24)
    private String resultado;

    @Column(name = "contexto", length = 24)
    private String contexto;

    @Column(name = "ator_usuario_id")
    private Long atorUsuarioId;

    @Column(name = "sujeito_usuario_id")
    private Long sujeitoUsuarioId;

    @Column(name = "ip_hash", length = 64, columnDefinition = "CHAR(64)")
    private String ipHash;

    @Column(name = "detalhes", columnDefinition = "JSON")
    private String detalhes;

    public Long getId() { return id; }
    public Instant getOcorridoEm() { return ocorridoEm; }
    public String getTipo() { return tipo; }
    public String getResultado() { return resultado; }
    public String getContexto() { return contexto; }
    public Long getAtorUsuarioId() { return atorUsuarioId; }
    public Long getSujeitoUsuarioId() { return sujeitoUsuarioId; }
    public String getIpHash() { return ipHash; }
    public String getDetalhes() { return detalhes; }

    public void preencher(Instant ocorridoEm, String tipo, String resultado, String contexto,
                          Long atorUsuarioId, Long sujeitoUsuarioId, String ipHash, String detalhes) {
        this.ocorridoEm = ocorridoEm;
        this.tipo = tipo;
        this.resultado = resultado;
        this.contexto = contexto;
        this.atorUsuarioId = atorUsuarioId;
        this.sujeitoUsuarioId = sujeitoUsuarioId;
        this.ipHash = ipHash;
        this.detalhes = detalhes;
    }
}
