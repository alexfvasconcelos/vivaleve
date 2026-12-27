package com.vivaleve.identidade.sessao;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vivaleve.comercial.AcessoAssinaturaFilter;
import com.vivaleve.comercial.AssinaturaService;
import com.vivaleve.compartilhado.config.VivaleveProperties;
import com.vivaleve.identidade.servico.Autorizacoes;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SegurancaConfig {
    @Bean
    public UserDetailsService userDetailsServiceSemUsuarioPadrao() {
        return username -> {
            throw new UsernameNotFoundException("Autenticacao gerenciada por AutenticacaoService");
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(VivaleveProperties properties) {
        CorsConfiguration app = new CorsConfiguration();
        app.setAllowedOrigins(List.of(properties.origem().app()));
        app.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        app.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN", "Accept"));
        app.setAllowCredentials(true);
        CorsConfiguration painel = new CorsConfiguration();
        painel.setAllowedOrigins(List.of(properties.origem().painel()));
        painel.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        painel.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN", "Accept"));
        painel.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/app/**", app);
        fonte.registerCorsConfiguration("/painel/**", painel);
        return fonte;
    }

    @Bean
    @Order(1)
    public SecurityFilterChain cadeiaPainel(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        var handlerCsrf = new XorCsrfTokenRequestAttributeHandler();
        http.securityMatcher("/painel/**")
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                        .csrfTokenRequestHandler(handlerCsrf))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/painel/auth/csrf", "/painel/auth/login",
                                "/painel/auth/bootstrap", "/painel/convites/aceitar").permitAll()
                        .requestMatchers("/painel/2fa/**", "/painel/auth/me", "/painel/auth/logout")
                        .hasAnyAuthority(Autorizacoes.PRE_2FA, "ROLE_ADMIN", "ROLE_NUTRICIONISTA")
                        .anyRequest().hasAnyRole("ADMIN", "NUTRICIONISTA"))
                .addFilterAfter(new Fator2ObrigatorioFilter(objectMapper), AuthorizationFilter.class)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain cadeiaApp(HttpSecurity http, AssinaturaService assinaturas, ObjectMapper objectMapper)
            throws Exception {
        var handlerCsrf = new XorCsrfTokenRequestAttributeHandler();
        http.cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                        .csrfTokenRequestHandler(handlerCsrf)
                        // Webhook do Asaas: servidor a servidor, autenticado por token próprio.
                        .ignoringRequestMatchers("/webhooks/asaas"))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/actuator/health", "/app/auth/csrf", "/app/auth/login",
                                "/app/auth/ativar", "/app/auth/ativar/email", "/app/auth/recuperar-senha/**",
                                "/app/consentimentos/versao-atual", "/app/consentimentos", "/app/quiz/**", "/app/oferta/**",
                                "/app/checkout", "/app/checkout/status", "/app/checkout/simular-confirmacao",
                                "/webhooks/asaas").permitAll()
                        .anyRequest().hasRole("MEMBRO"))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .addFilterAfter(new AcessoAssinaturaFilter(assinaturas, objectMapper), AuthorizationFilter.class)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }
}
