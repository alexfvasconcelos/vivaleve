package com.vivaleve.identidade.sessao;

import com.vivaleve.compartilhado.config.VivaleveProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.session.web.http.HttpSessionIdResolver;
import org.springframework.stereotype.Component;

@Component
public class PrefixoCookieHttpSessionIdResolver implements HttpSessionIdResolver {
    public static final String ATRIBUTO_CONTEXTO = "vivaleve.contexto";
    private final VivaleveProperties properties;

    public PrefixoCookieHttpSessionIdResolver(VivaleveProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<String> resolveSessionIds(HttpServletRequest request) {
        String nome = nomeCookie(request);
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return List.of();
        }
        return Arrays.stream(cookies)
                .filter(c -> nome.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank())
                .map(Cookie::getValue)
                .toList();
    }

    @Override
    public void setSessionId(HttpServletRequest request, HttpServletResponse response, String sessionId) {
        escreverCookie(request, response, sessionId, properties.sessao().maxAgeSeconds());
    }

    @Override
    public void expireSession(HttpServletRequest request, HttpServletResponse response) {
        escreverCookie(request, response, "", 0);
    }

    private void escreverCookie(HttpServletRequest request, HttpServletResponse response,
                                String valor, long maxAge) {
        String nome = nomeCookie(request);
        ResponseCookie cookie = ResponseCookie.from(nome, valor)
                .httpOnly(true)
                .secure(properties.sessao().secure())
                .sameSite(properties.sessao().sameSite())
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String nomeCookie(HttpServletRequest request) {
        // Lido e escrito pelo mesmo nome, vindo da configuração (permite nomes sem __Host- em dev HTTP).
        if (ContextoAcesso.paraCaminho(request.getRequestURI()) == ContextoAcesso.PAINEL) {
            return properties.sessao().cookiePainel();
        }
        return properties.sessao().cookieApp();
    }
}
