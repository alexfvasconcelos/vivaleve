package com.vivaleve.identidade.servico;

import com.vivaleve.identidade.dados.UsuarioPapelRepository;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class Autorizacoes {
    public static final String MEMBRO = "membro";
    public static final String NUTRICIONISTA = "nutricionista";
    public static final String ADMIN = "admin";
    public static final String PRE_2FA = "ROLE_PRE_2FA";

    private final UsuarioPapelRepository papeis;

    public Autorizacoes(UsuarioPapelRepository papeis) {
        this.papeis = papeis;
    }

    public List<String> papeisDoUsuario(Long usuarioId) {
        return papeis.findByUsuarioId(usuarioId).stream().map(p -> p.getPapel()).toList();
    }

    public List<GrantedAuthority> autoridades(Long usuarioId, boolean incluirPapeisReais) {
        if (!incluirPapeisReais) {
            return List.of(new SimpleGrantedAuthority(PRE_2FA));
        }
        return papeisDoUsuario(usuarioId).stream()
                .map(papel -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + papel.toUpperCase(java.util.Locale.ROOT)))
                .toList();
    }

    public boolean possuiPapelEquipe(Long usuarioId) {
        return papeisDoUsuario(usuarioId).stream()
                .anyMatch(p -> NUTRICIONISTA.equals(p) || ADMIN.equals(p));
    }
}
