package com.vivaleve.identidade.servico;

import com.vivaleve.compartilhado.web.ApiExceptionHandler.RegraNegocioException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

public final class ValidacaoIdentidade {
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private ValidacaoIdentidade() {}

    public static String normalizarEmail(String email) {
        if (email == null) {
            throw new RegraNegocioException("DADOS_INVALIDOS", "E-mail invalido", HttpStatus.BAD_REQUEST);
        }
        String normalizado = email.trim().toLowerCase(Locale.ROOT);
        if (normalizado.length() > 254 || !EMAIL.matcher(normalizado).matches()) {
            throw new RegraNegocioException("DADOS_INVALIDOS", "E-mail invalido", HttpStatus.BAD_REQUEST);
        }
        return normalizado;
    }

    // Assinante (app): mínimo de 6 caracteres, por decisão do produto (CHG-044). A equipe também usa 6 (com 2FA no painel).
    public static String validarSenhaAssinante(String senha) {
        if (senha == null || senha.length() < 6 || senha.length() > 128) {
            throw new RegraNegocioException("DADOS_INVALIDOS",
                    "Senha deve ter entre 6 e 128 caracteres", HttpStatus.BAD_REQUEST);
        }
        return senha;
    }

    public static String validarSenha(String senha) {
        if (senha == null || senha.length() < 6 || senha.length() > 128) {
            throw new RegraNegocioException("DADOS_INVALIDOS",
                    "Senha deve ter entre 6 e 128 caracteres", HttpStatus.BAD_REQUEST);
        }
        return senha;
    }

    public static String validarNome(String nome) {
        if (nome == null) {
            throw new RegraNegocioException("DADOS_INVALIDOS", "Nome invalido", HttpStatus.BAD_REQUEST);
        }
        String limpo = nome.trim();
        if (limpo.length() < 2 || limpo.length() > 120) {
            throw new RegraNegocioException("DADOS_INVALIDOS", "Nome deve ter entre 2 e 120 caracteres",
                    HttpStatus.BAD_REQUEST);
        }
        return limpo;
    }
}
