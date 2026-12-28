package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.auditoria.AuditoriaService;
import com.vivaleve.compartilhado.crypto.Argon2PasswordHasher;
import com.vivaleve.identidade.dados.PerfilUsuarioRepository;
import com.vivaleve.identidade.dados.UsuarioPapelRepository;
import com.vivaleve.identidade.dados.UsuarioRepository;
import com.vivaleve.identidade.dominio.PerfilUsuario;
import com.vivaleve.identidade.dominio.Usuario;
import com.vivaleve.identidade.dominio.UsuarioPapel;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EquipeService {
    private final UsuarioRepository usuarios;
    private final UsuarioPapelRepository papeis;
    private final PerfilUsuarioRepository perfis;
    private final Argon2PasswordHasher passwordHasher;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public EquipeService(UsuarioRepository usuarios, UsuarioPapelRepository papeis,
                         PerfilUsuarioRepository perfis, Argon2PasswordHasher passwordHasher,
                         AuditoriaService auditoria, Clock relogio) {
        this.usuarios = usuarios;
        this.papeis = papeis;
        this.perfis = perfis;
        this.passwordHasher = passwordHasher;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional
    public Usuario criar(String email, String nome, String senha, String papel, Long atorId, String ip) {
        String emailNormalizado = ValidacaoIdentidade.normalizarEmail(email);
        String nomeValido = ValidacaoIdentidade.validarNome(nome);
        ValidacaoIdentidade.validarSenha(senha);
        Instant agora = relogio.instant();
        Usuario usuario = new Usuario();
        usuario.preencher(UUID.randomUUID().toString(), emailNormalizado,
                passwordHasher.gerarHash(senha), agora);
        usuario.ativar(agora);
        usuario = usuarios.save(usuario);

        PerfilUsuario perfil = new PerfilUsuario();
        perfil.preencher(usuario.getId(), nomeValido, agora);
        perfis.save(perfil);

        UsuarioPapel papelUsuario = new UsuarioPapel();
        papelUsuario.preencher(usuario.getId(), papel, atorId, agora);
        papeis.save(papelUsuario);

        auditoria.registrar("USUARIO_EQUIPE_CRIADO", AuditoriaService.SUCESSO,
                "painel", atorId, usuario.getId(), ip, Map.of("papel", papel));
        return usuario;
    }

    // Convite aceito por quem já tem conta (ex.: assinante virando nutricionista): só acrescenta o papel.
    @Transactional
    public void atribuirPapel(Usuario usuario, String papel, Long atorId, String ip) {
        if (papeis.findByUsuarioId(usuario.getId()).stream().anyMatch(p -> papel.equals(p.getPapel()))) {
            return;
        }
        UsuarioPapel papelUsuario = new UsuarioPapel();
        papelUsuario.preencher(usuario.getId(), papel, atorId, relogio.instant());
        papeis.save(papelUsuario);
        auditoria.registrar("PAPEL_ATRIBUIDO", AuditoriaService.SUCESSO,
                "painel", atorId, usuario.getId(), ip, Map.of("papel", papel));
    }
}
