package com.vivaleve.identidade.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "consentimento_texto")
public class ConsentimentoTexto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, length = 80)
    private String codigo;

    @Column(name = "versao", nullable = false)
    private int versao;

    @Column(name = "titulo", nullable = false, length = 160)
    private String titulo;

    @Column(name = "conteudo", nullable = false, columnDefinition = "TEXT")
    private String conteudo;

    @Column(name = "base_legal", nullable = false, length = 120)
    private String baseLegal;

    @Column(name = "obrigatorio", nullable = false)
    private boolean obrigatorio;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public int getVersao() { return versao; }
    public String getTitulo() { return titulo; }
    public String getConteudo() { return conteudo; }
    public String getBaseLegal() { return baseLegal; }
    public boolean isObrigatorio() { return obrigatorio; }
    public Instant getCriadoEm() { return criadoEm; }

    public void preencher(String codigo, int versao, String titulo, String conteudo,
                          String baseLegal, boolean obrigatorio, Instant agora) {
        this.codigo = codigo;
        this.versao = versao;
        this.titulo = titulo;
        this.conteudo = conteudo;
        this.baseLegal = baseLegal;
        this.obrigatorio = obrigatorio;
        this.criadoEm = agora;
    }
}
