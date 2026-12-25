package com.vivaleve.identidade.sessao;

import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import com.vivaleve.identidade.servico.Autorizacoes;
import com.vivaleve.identidade.servico.SessaoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class SessaoAtual {
    private final Autorizacoes autorizacoes;

    public SessaoAtual(Autorizacoes autorizacoes) {
        this.autorizacoes = autorizacoes;
    }

    public Long usuarioId(HttpServletRequest request) {
        HttpSession sessao = request.getSession(false);
        if (sessao == null) {
            throw new RegraNegocioException("NAO_AUTENTICADO", "Sessao nao localizada", HttpStatus.UNAUTHORIZED);
        }
        Object valor = sessao.getAttribute(SessaoService.ATRIBUTO_USUARIO_ID);
        if (!(valor instanceof Long id)) {
            throw new RegraNegocioException("NAO_AUTENTICADO", "Sessao nao localizada", HttpStatus.UNAUTHORIZED);
        }
        return id;
    }

    public String publicId(HttpServletRequest request) {
        HttpSession sessao = request.getSession(false);
        return sessao == null ? null : (String) sessao.getAttribute(SessaoService.ATRIBUTO_PUBLIC_ID);
    }

    public boolean fator2Concluido(HttpServletRequest request) {
        HttpSession sessao = request.getSession(false);
        return sessao != null && Boolean.TRUE.equals(sessao.getAttribute(SessaoService.ATRIBUTO_FATOR2));
    }

    public void exigirAdmin(HttpServletRequest request) {
        if (!autorizacoes.papeisDoUsuario(usuarioId(request)).contains(Autorizacoes.ADMIN)) {
            throw new RegraNegocioException("ACESSO_NEGADO", "Acesso negado", HttpStatus.FORBIDDEN);
        }
    }

    public String idSessaoAnonima(HttpServletRequest request) {
        HttpSession sessao = request.getSession();
        return sessao.getId();
    }
}
