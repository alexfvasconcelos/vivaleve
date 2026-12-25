package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "usuario_totp")
public class UsuarioTotp {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false, unique = true)
    private Long usuarioId;

    @Column(name = "segredo_cifrado", nullable = false)
    private byte[] segredoCifrado;

    @Column(name = "chave_versao", nullable = false, length = 64)
    private String chaveVersao;

    @Column(name = "ultimo_passo")
    private Long ultimoPasso;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "ativado_em")
    private Instant ativadoEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public byte[] getSegredoCifrado() { return segredoCifrado; }
    public String getChaveVersao() { return chaveVersao; }
    public Long getUltimoPasso() { return ultimoPasso; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtivadoEm() { return ativadoEm; }
    public Instant getRevogadoEm() { return revogadoEm; }

    public void preencher(Long usuarioId, byte[] segredoCifrado, String chaveVersao, Instant agora) {
        this.usuarioId = usuarioId;
        this.segredoCifrado = segredoCifrado;
        this.chaveVersao = chaveVersao;
        this.criadoEm = agora;
    }

    public void ativar(Instant agora) {
        this.ativadoEm = agora;
    }

    public void atualizarUltimoPasso(long passo) {
        this.ultimoPasso = passo;
    }

    public void revogar(Instant agora) {
        this.revogadoEm = agora;
        this.ultimoPasso = null;
    }
}
