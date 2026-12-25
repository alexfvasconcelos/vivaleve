package com.vivaleve.identidade.sessao;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.compartilhado.config.VivaleveProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import static org.junit.jupiter.api.Assertions.*;

class SessaoCookieTest {
    private final VivaleveProperties properties = new VivaleveProperties(
            new VivaleveProperties.Sessao(true, "Lax", "__Host-VivaApp", "__Host-VivaPainel", 1800),
            null, null, null, null, null);

    @Test
    void resolveApenasCookieDoContextoDaRota() {
        PrefixoCookieHttpSessionIdResolver resolver = new PrefixoCookieHttpSessionIdResolver(properties);
        MockHttpServletRequest app = new MockHttpServletRequest("GET", "/app/auth/me");
        app.setCookies(new Cookie("__Host-VivaApp", "id-app"), new Cookie("__Host-VivaPainel", "id-painel"));
        assertEquals(java.util.List.of("id-app"), resolver.resolveSessionIds(app));

        MockHttpServletRequest painel = new MockHttpServletRequest("GET", "/painel/auth/me");
        painel.setCookies(new Cookie("__Host-VivaApp", "id-app"), new Cookie("__Host-VivaPainel", "id-painel"));
        assertEquals(java.util.List.of("id-painel"), resolver.resolveSessionIds(painel));

        MockHttpServletRequest semApp = new MockHttpServletRequest("GET", "/app/auth/me");
        semApp.setCookies(new Cookie("__Host-VivaPainel", "id-painel"));
        assertTrue(resolver.resolveSessionIds(semApp).isEmpty());
    }

    @Test
    void cookieTemAtributosHostSecureHttpOnlyPathESemDomain() {
        PrefixoCookieHttpSessionIdResolver resolver = new PrefixoCookieHttpSessionIdResolver(properties);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/painel/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        resolver.setSessionId(request, response, "abc123");
        String header = response.getHeader("Set-Cookie");
        assertNotNull(header);
        assertTrue(header.startsWith("__Host-VivaPainel=abc123"));
        assertTrue(header.contains("Path=/"));
        assertTrue(header.contains("Secure"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("SameSite=Lax"));
        assertFalse(header.contains("Domain="));

        MockHttpServletResponse expiracao = new MockHttpServletResponse();
        resolver.expireSession(request, expiracao);
        assertTrue(expiracao.getHeader("Set-Cookie").contains("Max-Age=0"));
    }

    @Test
    void filtroInvalidaSessaoDeContextoCruzado() throws Exception {
        ValidacaoContextoSessaoFilter filtro = new ValidacaoContextoSessaoFilter(new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/painel/admin/auditoria");
        MockHttpSession sessao = new MockHttpSession();
        sessao.setAttribute(PrefixoCookieHttpSessionIdResolver.ATRIBUTO_CONTEXTO, "app");
        request.setSession(sessao);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, (req, res) -> fail("Nao deveria prosseguir"));
        assertEquals(401, response.getStatus());
        assertTrue(sessao.isInvalid());
        assertTrue(response.getContentAsString().contains("SESSAO_CONTEXTO_INVALIDO"));
    }

    @Test
    void filtroCarimbaContextoEmSessaoSemAtributo() throws Exception {
        ValidacaoContextoSessaoFilter filtro = new ValidacaoContextoSessaoFilter(new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/painel/auth/csrf");
        MockHttpSession sessao = new MockHttpSession();
        request.setSession(sessao);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, (req, res) -> {});
        assertEquals(200, response.getStatus());
        assertEquals("painel", sessao.getAttribute(PrefixoCookieHttpSessionIdResolver.ATRIBUTO_CONTEXTO));
    }

    @Test
    void filtroExigeFator2NoPainelForaDasRotasLiberadas() throws Exception {
        Fator2ObrigatorioFilter filtro = new Fator2ObrigatorioFilter(new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/painel/admin/auditoria");
        MockHttpSession sessao = new MockHttpSession();
        sessao.setAttribute("vivaleve.fator2", false);
        request.setSession(sessao);
        MockHttpServletResponse response = new MockHttpServletResponse();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "public-1", null, java.util.List.of(
                                new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_PRE_2FA"))));
        try {
            filtro.doFilter(request, response, (req, res) -> fail("Nao deveria prosseguir"));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("FATOR2_PENDENTE"));

        MockHttpServletRequest liberada = new MockHttpServletRequest("POST", "/painel/2fa/validar");
        MockHttpServletResponse ok = new MockHttpServletResponse();
        filtro.doFilter(liberada, ok, (req, res) -> {});
        assertEquals(200, ok.getStatus());

        MockHttpServletRequest anonima = new MockHttpServletRequest("POST", "/painel/auth/bootstrap");
        MockHttpServletResponse respostaAnonima = new MockHttpServletResponse();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.AnonymousAuthenticationToken(
                        "key", "anonymousUser", java.util.List.of(
                                new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        try {
            filtro.doFilter(anonima, respostaAnonima, (req, res) -> {});
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertEquals(200, respostaAnonima.getStatus());
    }

    @Test
    void mapeamentoDeContextoPorPrefixo() {
        assertEquals(ContextoAcesso.PAINEL, ContextoAcesso.paraCaminho("/painel/auth/me"));
        assertEquals(ContextoAcesso.APP, ContextoAcesso.paraCaminho("/app/auth/me"));
        assertEquals(ContextoAcesso.APP, ContextoAcesso.paraCaminho("/actuator/health"));
    }
}
