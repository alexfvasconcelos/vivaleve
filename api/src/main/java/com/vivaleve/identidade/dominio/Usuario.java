package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "usuario")
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 36, unique = true, columnDefinition = "CHAR(36)")
    private String publicId;

    @Column(name = "email", nullable = false, length = 254, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 255)
    private String senhaHash;

    @Column(name = "estado", nullable = false, length = 32)
    private String estado;

    @Column(name = "tentativas_falha", nullable = false)
    private int tentativasFalha;

    @Column(name = "bloqueado_ate")
    private Instant bloqueadoAte;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "ativado_em")
    private Instant ativadoEm;

    @Column(name = "bloqueado_em")
    private Instant bloqueadoEm;

    @Column(name = "encerrado_em")
    private Instant encerradoEm;

    @Version
    @Column(name = "versao", nullable = false)
    private long versao;

    public Long getId() { return id; }
    public String getPublicId() { return publicId; }
    public String getEmail() { return email; }
    public String getSenhaHash() { return senhaHash; }
    public String getEstado() { return estado; }
    public int getTentativasFalha() { return tentativasFalha; }
    public Instant getBloqueadoAte() { return bloqueadoAte; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
    public Instant getAtivadoEm() { return ativadoEm; }
    public Instant getBloqueadoEm() { return bloqueadoEm; }
    public Instant getEncerradoEm() { return encerradoEm; }
    public long getVersao() { return versao; }

    public void preencher(String publicId, String email, String senhaHash, Instant agora) {
        this.publicId = publicId;
        this.email = email;
        this.senhaHash = senhaHash;
        this.estado = "pendente_ativacao";
        this.tentativasFalha = 0;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    public void atualizarSenha(String senhaHash, Instant agora) {
        this.senhaHash = senhaHash;
        this.tentativasFalha = 0;
        this.bloqueadoAte = null;
        this.atualizadoEm = agora;
    }

    public void ativar(Instant agora) {
        if (!"pendente_ativacao".equals(estado)) {
            throw new IllegalStateException("Conta nao esta pendente de ativacao");
        }
        this.estado = "ativa";
        this.ativadoEm = agora;
        this.atualizadoEm = agora;
    }

    public void registrarFalha(Instant agora, int limite, long segundosBloqueio) {
        this.tentativasFalha++;
        this.atualizadoEm = agora;
        if (this.tentativasFalha >= limite) {
            this.estado = "bloqueada";
            this.bloqueadoAte = agora.plusSeconds(segundosBloqueio);
            this.bloqueadoEm = agora;
        }
    }

    public void limparFalhas(Instant agora) {
        this.tentativasFalha = 0;
        this.bloqueadoAte = null;
        this.atualizadoEm = agora;
    }

    public void desbloquearSeExpirado(Instant agora) {
        if ("bloqueada".equals(estado) && bloqueadoAte != null && !bloqueadoAte.isAfter(agora)) {
            this.estado = "ativa";
            this.tentativasFalha = 0;
            this.bloqueadoAte = null;
            this.atualizadoEm = agora;
        }
    }

    public boolean podeAutenticar(Instant agora) {
        return "ativa".equals(estado) && (bloqueadoAte == null || !bloqueadoAte.isAfter(agora));
    }
}
