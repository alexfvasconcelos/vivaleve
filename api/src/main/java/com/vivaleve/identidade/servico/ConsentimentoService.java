package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.ConsentimentoRepository;
import com.vivaleve.identidade.dados.ConsentimentoTextoRepository;
import com.vivaleve.identidade.dados.ConsentimentoVinculoRepository;
import com.vivaleve.identidade.dados.UsuarioRepository;
import com.vivaleve.identidade.dominio.Consentimento;
import com.vivaleve.identidade.dominio.ConsentimentoTexto;
import com.vivaleve.identidade.dominio.ConsentimentoVinculo;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsentimentoService {
    private final ConsentimentoTextoRepository textos;
    private final ConsentimentoRepository consentimentos;
    private final ConsentimentoVinculoRepository vinculos;
    private final UsuarioRepository usuarios;
    private final TokenDigester digester;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public ConsentimentoService(ConsentimentoTextoRepository textos, ConsentimentoRepository consentimentos,
                                ConsentimentoVinculoRepository vinculos, UsuarioRepository usuarios,
                                TokenDigester digester, AuditoriaService auditoria, Clock relogio) {
        this.textos = textos;
        this.consentimentos = consentimentos;
        this.vinculos = vinculos;
        this.usuarios = usuarios;
        this.digester = digester;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional
    public ConsentimentoTexto registrarTexto(String codigo, int versao, String titulo, String conteudo,
                                             String baseLegal, boolean obrigatorio, Long adminId, String ip) {
        if (codigo == null || codigo.isBlank() || versao <= 0 || titulo == null || titulo.isBlank()
                || conteudo == null || conteudo.isBlank() || baseLegal == null || baseLegal.isBlank()) {
            throw new RegraNegocioException("DADOS_INVALIDOS", "Texto de consentimento incompleto",
                    HttpStatus.BAD_REQUEST);
        }
        if (textos.findByCodigoOrderByVersaoDesc(codigo).stream().anyMatch(t -> t.getVersao() == versao)) {
            throw new RegraNegocioException("VERSAO_DUPLICADA", "Versao ja registrada", HttpStatus.CONFLICT);
        }
        ConsentimentoTexto texto = new ConsentimentoTexto();
        texto.preencher(codigo.trim(), versao, titulo.trim(), conteudo.trim(), baseLegal.trim(),
                obrigatorio, relogio.instant());
        texto = textos.save(texto);
        auditoria.registrar("CONSENTIMENTO_TEXTO_CRIADO", AuditoriaService.SUCESSO,
                "painel", adminId, null, ip, Map.of("codigo", texto.getCodigo(), "versao", versao));
        return texto;
    }

    @Transactional(readOnly = true)
    public ConsentimentoTexto versaoAtual(String codigo) {
        return textos.findFirstByCodigoOrderByVersaoDesc(codigo)
                .orElseThrow(() -> new RegraNegocioException("TEXTO_AUSENTE",
                        "Texto de consentimento nao disponivel", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public Consentimento registrar(Long textoId, boolean aceito, Long usuarioId, String sessaoAnonimaId,
                                   String ip, String contexto) {
        if ((usuarioId == null) == (sessaoAnonimaId == null)) {
            throw new RegraNegocioException("SUJEITO_INVALIDO", "Sujeito do consentimento invalido",
                    HttpStatus.BAD_REQUEST);
        }
        ConsentimentoTexto texto = textos.findById(textoId)
                .orElseThrow(() -> new RegraNegocioException("TEXTO_AUSENTE",
                        "Texto de consentimento nao localizado", HttpStatus.NOT_FOUND));
        if (texto.isObrigatorio() && !aceito) {
            throw new RegraNegocioException("CONSENTIMENTO_OBRIGATORIO",
                    "Este consentimento e obrigatorio", HttpStatus.BAD_REQUEST);
        }
        if (usuarioId != null && !usuarios.existsById(usuarioId)) {
            throw new RegraNegocioException("SUJEITO_INVALIDO", "Sujeito do consentimento invalido",
                    HttpStatus.BAD_REQUEST);
        }
        Consentimento evento = new Consentimento();
        evento.preencher(UUID.randomUUID().toString(), usuarioId,
                sessaoAnonimaId == null ? null : digester.hash(sessaoAnonimaId),
                texto.getId(), aceito, relogio.instant(), ip == null ? null : digester.hash(ip));
        evento = consentimentos.save(evento);
        // Sujeito anônimo (quiz): o próprio registro em consentimento é a evidência; a auditoria
        // exige ator ou sujeito identificado (pendência registrada em 06 §8.4).
        if (usuarioId != null) {
            auditoria.registrar(aceito ? "CONSENTIMENTO_ACEITO" : "CONSENTIMENTO_REVOGADO",
                    AuditoriaService.SUCESSO, contexto, usuarioId, usuarioId, ip,
                    Map.of("textoId", texto.getId(), "codigo", texto.getCodigo(), "versao", texto.getVersao()));
        }
        return evento;
    }

    @Transactional
    public void vincularAnonimo(String consentimentoPublicId, Long usuarioId, String ip) {
        Consentimento evento = consentimentos.findByPublicId(consentimentoPublicId)
                .orElseThrow(() -> new RegraNegocioException("CONSENTIMENTO_AUSENTE",
                        "Consentimento nao localizado", HttpStatus.NOT_FOUND));
        if (evento.getUsuarioId() != null || evento.getSessaoAnonimaIdHash() == null) {
            throw new RegraNegocioException("VINCULO_INVALIDO", "Consentimento nao e anonimo",
                    HttpStatus.BAD_REQUEST);
        }
        if (vinculos.findByConsentimentoId(evento.getId()).isPresent()) {
            throw new RegraNegocioException("VINCULO_DUPLICADO", "Consentimento ja vinculado",
                    HttpStatus.CONFLICT);
        }
        ConsentimentoVinculo vinculo = new ConsentimentoVinculo();
        vinculo.preencher(evento.getId(), usuarioId, relogio.instant());
        vinculos.save(vinculo);
        auditoria.registrar("CONSENTIMENTO_VINCULADO", AuditoriaService.SUCESSO,
                "app", usuarioId, usuarioId, ip, Map.of("consentimentoPublicId", consentimentoPublicId));
    }
}
