package com.vivaleve.compartilhado.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "outbox_mensagem")
public class OutboxMensagem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tipo", nullable = false, length = 80)
    private String tipo;

    @Column(name = "destino", nullable = false, length = 254)
    private String destino;

    @Column(name = "payload", nullable = false, columnDefinition = "JSON")
    private String payload;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "tentativas", nullable = false)
    private int tentativas;

    @Column(name = "proxima_tentativa_em", nullable = false)
    private Instant proximaTentativaEm;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "enviado_em")
    private Instant enviadoEm;

    @Column(name = "ultimo_erro", length = 500)
    private String ultimoErro;

    public Long getId() { return id; }
    public String getTipo() { return tipo; }
    public String getDestino() { return destino; }
    public String getPayload() { return payload; }
    public String getStatus() { return status; }
    public int getTentativas() { return tentativas; }
    public Instant getProximaTentativaEm() { return proximaTentativaEm; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getEnviadoEm() { return enviadoEm; }
    public String getUltimoErro() { return ultimoErro; }

    public void preencher(String tipo, String destino, String payload, Instant agora) {
        this.tipo = tipo;
        this.destino = destino;
        this.payload = payload;
        this.status = "pendente";
        this.tentativas = 0;
        this.criadoEm = agora;
        this.proximaTentativaEm = agora;
    }

    public void registrarFalha(String erro, Instant proximaTentativa) {
        this.tentativas++;
        this.status = "falha";
        this.ultimoErro = erro == null ? null : erro.substring(0, Math.min(500, erro.length()));
        this.proximaTentativaEm = proximaTentativa;
    }

    public void marcarEnviada(Instant agora) {
        this.status = "enviada";
        this.enviadoEm = agora;
        this.ultimoErro = null;
    }
}
