package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sessao_usuario")
public class SessaoUsuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "dispositivo_id")
    private Long dispositivoId;

    @Column(name = "contexto", nullable = false, length = 20)
    private String contexto;

    @Column(name = "sessao_id_hash", nullable = false, length = 64, unique = true, columnDefinition = "CHAR(64)")
    private String sessaoIdHash;

    @Column(name = "fator2_concluido", nullable = false)
    private boolean fator2Concluido;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "revogada_em")
    private Instant revogadaEm;

    @Column(name = "ip_hash", length = 64, columnDefinition = "CHAR(64)")
    private String ipHash;

    @Column(name = "user_agent_hash", length = 64, columnDefinition = "CHAR(64)")
    private String userAgentHash;

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public Long getDispositivoId() { return dispositivoId; }
    public String getContexto() { return contexto; }
    public String getSessaoIdHash() { return sessaoIdHash; }
    public boolean isFator2Concluido() { return fator2Concluido; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getExpiraEm() { return expiraEm; }
    public Instant getRevogadaEm() { return revogadaEm; }
    public String getIpHash() { return ipHash; }
    public String getUserAgentHash() { return userAgentHash; }

    public void preencher(Long usuarioId, Long dispositivoId, String contexto, String sessaoIdHash,
                          boolean fator2Concluido, Instant criadoEm, Instant expiraEm,
                          String ipHash, String userAgentHash) {
        this.usuarioId = usuarioId;
        this.dispositivoId = dispositivoId;
        this.contexto = contexto;
        this.sessaoIdHash = sessaoIdHash;
        this.fator2Concluido = fator2Concluido;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
        this.ipHash = ipHash;
        this.userAgentHash = userAgentHash;
    }

    public void concluirFator2() {
        this.fator2Concluido = true;
    }

    public void atualizarSessaoIdHash(String sessaoIdHash) {
        this.sessaoIdHash = sessaoIdHash;
    }

    public void revogar(Instant agora) {
        this.revogadaEm = agora;
    }
}
