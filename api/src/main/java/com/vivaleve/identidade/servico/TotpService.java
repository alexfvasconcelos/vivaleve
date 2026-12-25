package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.AesGcmCipher;
import com.vivaleve.compartilhado.crypto.TokenDigester;
import com.vivaleve.compartilhado.crypto.Totp;
import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.dados.CodigoRecuperacao2faRepository;
import com.vivaleve.identidade.dados.UsuarioTotpRepository;
import com.vivaleve.identidade.dominio.CodigoRecuperacao2fa;
import com.vivaleve.identidade.dominio.UsuarioTotp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TotpService {
    private static final String CONTEXTO_CIFRA = "usuario_totp";
    private static final String CAMPO_SEGREDO = "segredo";
    private static final int QTD_CODIGOS_RECUPERACAO = 8;
    private static final String ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final UsuarioTotpRepository registros;
    private final CodigoRecuperacao2faRepository codigos;
    private final AesGcmCipher cipher;
    private final Totp totp;
    private final TokenDigester digester;
    private final Autorizacoes autorizacoes;
    private final SessaoService sessaoService;
    private final AuditoriaService auditoria;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();

    public TotpService(UsuarioTotpRepository registros, CodigoRecuperacao2faRepository codigos,
                       AesGcmCipher cipher, Totp totp, TokenDigester digester, Autorizacoes autorizacoes,
                       SessaoService sessaoService, AuditoriaService auditoria, Clock relogio) {
        this.registros = registros;
        this.codigos = codigos;
        this.cipher = cipher;
        this.totp = totp;
        this.digester = digester;
        this.autorizacoes = autorizacoes;
        this.sessaoService = sessaoService;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public record ConfiguracaoIniciada(String segredoBase32, String uriProvisionamento) {}
    public record ConfiguracaoConfirmada(List<String> codigosRecuperacao) {}

    @Transactional
    public ConfiguracaoIniciada iniciarConfiguracao(Long usuarioId, String email, String ip) {
        if (registros.findByUsuarioId(usuarioId).filter(r -> r.getAtivadoEm() != null).isPresent()) {
            throw new RegraNegocioException("TOTP_JA_ATIVO", "2FA ja esta ativa", HttpStatus.CONFLICT);
        }
        String segredo = totp.gerarSegredoBase32();
        byte[] cifrado = cipher.cifrar(segredo, CONTEXTO_CIFRA, CAMPO_SEGREDO);
        UsuarioTotp registro = registros.findByUsuarioId(usuarioId).orElseGet(UsuarioTotp::new);
        registro.preencher(usuarioId, cifrado, cipher.versaoChave(), relogio.instant());
        registros.save(registro);
        auditoria.registrar("TOTP_CONFIGURACAO_INICIADA", AuditoriaService.SUCESSO,
                "painel", usuarioId, usuarioId, ip, Map.of());
        return new ConfiguracaoIniciada(segredo, totp.uriProvisionamento("Vivaleve", email, segredo));
    }

    @Transactional
    public ConfiguracaoConfirmada confirmarConfiguracao(Long usuarioId, String codigo,
                                                        HttpServletRequest request, HttpSession session, String ip) {
        UsuarioTotp registro = registros.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new RegraNegocioException("TOTP_NAO_CONFIGURADO",
                        "Configuracao de 2FA nao iniciada", HttpStatus.BAD_REQUEST));
        if (registro.getAtivadoEm() != null) {
            throw new RegraNegocioException("TOTP_JA_ATIVO", "2FA ja esta ativa", HttpStatus.CONFLICT);
        }
        String segredo = cipher.decifrar(registro.getSegredoCifrado(), CONTEXTO_CIFRA, CAMPO_SEGREDO);
        long passo = totp.passoAtual(relogio.instant());
        if (!totp.validar(segredo, codigo, relogio.instant(), registro.getUltimoPasso())
                || registros.atualizarPassoAtomicamente(registro.getId(), passo) == 0) {
            auditoria.registrar("TOTP_CONFIRMACAO_FALHA", AuditoriaService.FALHA,
                    "painel", usuarioId, usuarioId, ip, Map.of());
            throw new RegraNegocioException("CODIGO_INVALIDO", "Codigo invalido", HttpStatus.BAD_REQUEST);
        }
        registro.atualizarUltimoPasso(passo);
        registro.ativar(relogio.instant());
        registros.save(registro);
        List<String> gerados = gerarCodigosRecuperacao(usuarioId);
        concluirFator2(usuarioId, request, session);
        auditoria.registrar("TOTP_ATIVADO", AuditoriaService.SUCESSO,
                "painel", usuarioId, usuarioId, ip, Map.of("codigosRecuperacao", gerados.size()));
        return new ConfiguracaoConfirmada(gerados);
    }

    @Transactional
    public void validarCodigo(Long usuarioId, String codigo, HttpServletRequest request,
                              HttpSession session, String ip) {
        UsuarioTotp registro = registros.findByUsuarioId(usuarioId)
                .filter(r -> r.getAtivadoEm() != null && r.getRevogadoEm() == null)
                .orElseThrow(() -> new RegraNegocioException("TOTP_NAO_ATIVO",
                        "2FA nao esta ativa", HttpStatus.FORBIDDEN));
        String segredo = cipher.decifrar(registro.getSegredoCifrado(), CONTEXTO_CIFRA, CAMPO_SEGREDO);
        long passo = totp.passoAtual(relogio.instant());
        if (!totp.validar(segredo, codigo, relogio.instant(), registro.getUltimoPasso())
                || registros.atualizarPassoAtomicamente(registro.getId(), passo) == 0) {
            auditoria.registrar("TOTP_VALIDACAO_FALHA", AuditoriaService.FALHA,
                    "painel", usuarioId, usuarioId, ip, Map.of());
            throw new RegraNegocioException("CODIGO_INVALIDO", "Codigo invalido ou reutilizado",
                    HttpStatus.BAD_REQUEST);
        }
        registro.atualizarUltimoPasso(passo);
        registros.save(registro);
        concluirFator2(usuarioId, request, session);
        auditoria.registrar("TOTP_VALIDADO", AuditoriaService.SUCESSO,
                "painel", usuarioId, usuarioId, ip, Map.of());
    }

    @Transactional
    public void validarCodigoRecuperacao(Long usuarioId, String codigo, HttpServletRequest request,
                                         HttpSession session, String ip) {
        CodigoRecuperacao2fa registro = codigos.findByCodigoHash(digester.hash(codigo))
                .filter(c -> c.getUsuarioId().equals(usuarioId))
                .orElseThrow(() -> new RegraNegocioException("CODIGO_INVALIDO", "Codigo invalido",
                        HttpStatus.BAD_REQUEST));
        if (codigos.consumir(registro.getId(), relogio.instant()) == 0) {
            throw new RegraNegocioException("CODIGO_INVALIDO", "Codigo invalido ou reutilizado",
                    HttpStatus.BAD_REQUEST);
        }
        concluirFator2(usuarioId, request, session);
        auditoria.registrar("RECUPERACAO_2FA_UTILIZADA", AuditoriaService.SUCESSO,
                "painel", usuarioId, usuarioId, ip, Map.of());
    }

    @Transactional
    public void revogar(Long usuarioId, Long atorId, String ip) {
        registros.findByUsuarioId(usuarioId).ifPresent(registro -> {
            registro.revogar(relogio.instant());
            registros.save(registro);
        });
        auditoria.registrar("TOTP_REVOGADO", AuditoriaService.SUCESSO,
                "painel", atorId, usuarioId, ip, Map.of());
    }

    private void concluirFator2(Long usuarioId, HttpServletRequest request, HttpSession session) {
        sessaoService.rotacionar(request, session, true);
        session.setAttribute(SessaoService.ATRIBUTO_FATOR2, true);
        SessaoService.salvarAutenticacao(session, new UsernamePasswordAuthenticationToken(
                session.getAttribute(SessaoService.ATRIBUTO_PUBLIC_ID), null,
                autorizacoes.autoridades(usuarioId, true)));
    }

    private List<String> gerarCodigosRecuperacao(Long usuarioId) {
        List<String> gerados = new ArrayList<>();
        for (int i = 0; i < QTD_CODIGOS_RECUPERACAO; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 10; j++) {
                sb.append(ALFABETO_CODIGO.charAt(aleatorio.nextInt(ALFABETO_CODIGO.length())));
            }
            String codigo = sb.toString();
            CodigoRecuperacao2fa registro = new CodigoRecuperacao2fa();
            registro.preencher(usuarioId, digester.hash(codigo), relogio.instant());
            codigos.save(registro);
            gerados.add(codigo);
        }
        return gerados;
    }
}
