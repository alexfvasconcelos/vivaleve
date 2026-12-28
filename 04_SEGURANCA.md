# 04 — SEGURANÇA, IDENTIDADE E PRIVACIDADE

## 1. Princípios

- Segurança por padrão e menor privilégio.
- Autorização sempre no backend.
- Identificador enviado pelo frontend nunca prova propriedade.
- Não registrar senhas, tokens, cookies, segredos ou dados de saúde em logs.
- Segredos fora do código-fonte.
- HTTPS em produção.
- Mensagens de erro sem exposição de existência de contas ou detalhes internos.

## 2. Contas e papéis

Papéis iniciais previstos:
- `membro`;
- `nutricionista`;
- `admin`.

Cadastro público desabilitado. Membros são criados pelo fluxo comercial interno aprovado; equipe por convite. O primeiro administrador exige bootstrap operacional protegido, de uso único, auditado e sem senha fixa.

Nutricionista só acessa casos atribuídos e dados mínimos necessários. Papel administrativo não concede automaticamente acesso irrestrito a dados clínicos.

## 3. Estados de conta

- `pendente_ativacao`;
- `ativa`;
- `bloqueada`;
- `encerrada`.

Expiração de convite/token não encerra nem apaga automaticamente a conta. Encerramento de acesso é diferente de exclusão/anonymização LGPD.

## 4. Senhas e tokens

- Argon2id, com parâmetros documentados.
- Senha nunca armazenada em texto puro.
- Tokens de ativação/recuperação: aleatórios, uso único, expiração e armazenamento somente como hash.
- Recuperação não remove 2FA.
- Respostas de recuperação não revelam se e-mail existe.
- Rate limiting progressivo por conta/IP/contexto, evitando bloqueio abusivo por terceiros.

Política de tamanho e bloqueio de senhas comprometidas deve ser documentada e validada com a versão efetiva da aplicação.

## 5. Sessões app/painel

Cookies previstos:
- `__Host-VivaApp`;
- `__Host-VivaPainel`.

Atributos:
- `Secure`;
- `HttpOnly`;
- `Path=/`;
- `SameSite` definido conforme fluxo e validado em navegador;
- sem `Domain`.

Importante: duas `SecurityFilterChain` não garantem, sozinhas, seleção independente dos cookies, pois a resolução da sessão ocorre antes da cadeia. Implementar e testar um `HttpSessionIdResolver` consciente do prefixo da rota, com contexto de sessão (`app` ou `painel`) validado no backend.

Testar login simultâneo, logout/expiração independente e rejeição cruzada dos cookies.

Spring Session JDBC (tabelas `SPRING_SESSION` no MariaDB) é a fonte do estado de sessão. A tabela relacional de sessões guarda metadados e deve permitir revogação individual sem expor ID de sessão em texto puro.

## 6. 2FA

- TOTP para equipe.
- Segredo cifrado em repouso.
- Códigos de recuperação armazenados como hash e exibidos uma única vez.
- Proteção contra reutilização do mesmo passo TOTP, com atualização atômica.
- Sessão do painel permanece limitada até completar 2FA.
- Redefinição de 2FA auditada e com revogação de sessões.
- Procedimento de emergência para perda do 2FA do único administrador, fora do fluxo público.

## 7. Criptografia

- AES-256-GCM para dados que exijam criptografia de campo.
- Nonce aleatório de 12 bytes.
- Chaves fora do banco.
- Identificador de versão de chave.
- AAD vinculando valor ao contexto/tabela/campo.
- HMAC com chave separada para índices determinísticos, quando necessário.
- Rotação de chaves documentada e testada.
- Não coletar dados pessoais reais apenas para testar o componente.

## 8. Consentimentos

- Textos versionados e imutáveis.
- Registrar exatamente a versão apresentada.
- Finalidades separadas.
- Marketing opcional e separado.
- Termos de Uso, Aviso de Privacidade e consentimento não são conceitos intercambiáveis.
- Consentimento anônimo pode ser vinculado posteriormente sem alterar o evento original.
- Base legal, textos e retenção precisam de validação jurídica antes da produção.
- CHG-048: navegação técnica do quiz vinculada somente à sessão existente, sem rastreamento entre sites ou novos identificadores de pessoa. Eventos aceitam apenas etapa validada e tipo (`visualizacao` ou `clique`); respostas confirmadas são marcadas no backend. Nenhum conteúdo de resposta, contato ou IP é copiado para `quiz_navegacao`. Retenção acompanha a exclusão da sessão. Relatório exclusivamente agregado em `/painel/quiz/navegacao`, protegido pela autenticação e 2FA da equipe, sem IDs individuais no retorno. Endpoint público de evento exige cookie de quiz válido, CSRF e limite de requisições.

## 9. Menores

Se o produto for restrito a maiores de 18 anos, verificar idade antes de coletar dados de saúde e interromper o fluxo conforme política aprovada. Não inventar exceções ou fluxo de responsáveis.

## 10. Banco indisponível

Falha ao validar sessão deve negar acesso (fail-closed). Não aceitar sessão antiga nem estado de autorização desatualizado. Sem banco, login e requisições devem falhar com resposta controlada, sem fallback inseguro.

## 11. Implementação da Etapa 01 — matriz de papéis/permissões

| Recurso | Anônimo | `ROLE_PRE_2FA` (painel, antes de TOTP) | `membro` (app) | `nutricionista` (painel + 2FA) | `admin` (painel + 2FA) |
|---|---|---|---|---|---|
| `/app/auth/csrf`, `/app/auth/login`, `/app/auth/ativar`, `/app/auth/recuperar-senha/**` | permitido | — | — | — | — |
| `/app/auth/me`, `/app/auth/logout`, `/app/contas/me/perfil`, `/app/consentimentos/**` | negado | — | permitido (somente próprio recurso) | — | — |
| `/painel/auth/csrf`, `/painel/auth/login`, `/painel/convites/aceitar` | permitido | — | — | — | — |
| `/painel/auth/me`, `/painel/auth/logout`, `/painel/2fa/**` | negado | permitido somente para 2FA/saída | negado | permitido | permitido |
| `/painel/contas`, `/painel/convites`, `/painel/admin/**` | negado | negado (`403 FATOR2_PENDENTE`) | negado | negado | permitido |

`Fator2ObrigatorioFilter` bloqueia qualquer rota `/painel/**` fora `/painel/2fa/**`, `/painel/auth/logout`, `/painel/auth/me`, `/painel/auth/csrf` quando `fator2_concluido` é `false`. Autorização de propriedade é verificada no backend; nenhum identificador enviado pelo frontend prova posse.

## 12. Cookies, sessões e fail-closed implementados

- `PrefixoCookieHttpSessionIdResolver` implementa `HttpSessionIdResolver` do Spring Session: seleciona `__Host-VivaApp` para `/app/**` e `__Host-VivaPainel` para `/painel/**`; grava `ResponseCookie` com `Secure` (`vivaleve.sessao.secure`, padrão `true`), `HttpOnly`, `Path=/`, `SameSite` configurável, sem `Domain`; expiração usa `expireSession` (Spring Session 3.5).
- `ValidacaoContextoSessaoFilter` (`@Order(HIGHEST_PRECEDENCE + 60)`) rejeita sessão criada em contexto diverso com `401 SESSAO_CONTEXTO_INVALIDO` e invalida a sessão.
- `SessaoDisponibilidadeFilter` (`@Order(HIGHEST_PRECEDENCE + 10)`, antes do `SessionRepositoryFilter`) valida a conexão com o MariaDB e captura `DataAccessException` da gravação da sessão; sem banco responde `503 SESSAO_INDISPONIVEL` em JSON.
- `TaxaLimiteService`: tabela `taxa_limite` (hash SHA-256 da chave, upsert atômico, transação própria), limites `5`/email+IP e `40`/IP em janela de 15 min. Verificado em 25/12/2026: contador chega a 7 após 7 tentativas.
- Sessão Spring em `SPRING_SESSION`/`SPRING_SESSION_ATTRIBUTES` (migração V2); tabela `sessao_usuario` mantém apenas metadados e hash do `sessao_id`, nunca o ID claro.
- Cookies `__Host-` com `Secure` exigem contexto HTTPS no navegador; em HTTP local de desenvolvimento o navegador não aceita o prefixo `__Host-`. Evidência de browser permanece pendente de TLS local. Sem `Secure` (`SECURE_COOKIE=false`), navegadores e o curl rejeitam o prefixo `__Host-`.

## 13. Contratos HTTP da Etapa 01

| Método e rota | Corpo / resposta principal | Observação |
|---|---|---|
| `GET /app/auth/csrf`, `GET /painel/auth/csrf` | `{headerName, parameterName, token}` | CSRF de sessão; enviar `X-CSRF-TOKEN` nas mutações |
| `POST /app/auth/login` | `{email, senha}` → `200 {publicId, contexto:"app", papeis}` | Exige papel `membro` |
| `POST /painel/auth/login` | `{email, senha}` → `200 {publicId, contexto:"painel", fator2Concluido:false, totpAtivo, papeis:[]}` | Exige `nutricionista`/`admin`; emite `ROLE_PRE_2FA` |
| `POST /app/auth/logout`, `POST /painel/auth/logout` | `204` | Invalida somente a sessão do contexto |
| `GET /app/auth/me`, `GET /painel/auth/me` | dados da sessão/papéis/2FA | Usado pelo frontend para estado |
| `POST /app/auth/ativar` | `{token}` | Token de uso único, hash SHA-256 persistido |
| `POST /app/auth/recuperar-senha/solicitar` | `{email}` → `202` | Não revela existência da conta |
| `POST /app/auth/recuperar-senha/redefinir` | `{token, novaSenha}` → `204` | Não remove 2FA |
| `POST /painel/auth/bootstrap` | `{token, email, nome, senha}` → `201 {publicId}` | Uso único via `bootstrap_controle`; `VIVALEVE_BOOTSTRAP_TOKEN_HASH` |
| `GET/PUT /app/contas/me/perfil` | `{nome}` | Propriedade verificada no backend |
| `GET /app/consentimentos/versao-atual?codigo=` | `{id, codigo, versao, titulo, conteudo, baseLegal, obrigatorio}` | Sem textos jurídicos inventados |
| `POST /app/consentimentos`, `POST /app/consentimentos/vincular` | `{textoId, aceito}` → `201 {publicId}` / `{consentimentoPublicId}` → `204` | Evento imutável; vínculo não altera evento original |
| `POST /painel/contas` | criação interna de `membro` | `admin` + 2FA |
| `POST /painel/convites`, `POST /painel/convites/aceitar` | convite `nutricionista`/`admin` / aceite público | Token em claro apenas na resposta única |
| `POST /painel/2fa/configurar/iniciar`, `/confirmar`, `/2fa/validar`, `/2fa/validar-recuperacao`, `/revogar` | segredo Base32 + URI / códigos de recuperação única / validação | TOTP RFC6238 6 dígitos, ±1 passo, anti-replay atômico |
| `POST/GET /painel/admin/consentimentos/textos`, `/painel/admin/auditoria`, `/painel/admin/outbox` | listagem/registro | Somente `admin` + 2FA |

Contrato OpenAPI 3.1 formal: `docs/openapi/etapa01.yaml` (27 paths, derivado dos controllers implementados).

## 14. Criptografia e chaves

- `VIVALEVE_CRYPTO_KEY`: Base64 de 32 bytes, obrigatória na inicialização; `VIVALEVE_CRYPTO_KEY_VERSION` (padrão `v1`) compõe o AAD. Ausência ou tamanho inválido impede o start (`AesGcmCipher`).
- Formato do registro cifrado: `"V1"` (2 bytes ASCII) + nonce GCM de 12 bytes + ciphertext/tag; AAD `vivaleve:<contexto>:<campo>:<versaoDaChave>`.
- `TokenDerivacaoService`: HMAC-SHA256 com a mesma chave, vinculando tipo do token + `public_id` do token + `public_id` do usuário; apenas `SHA-256` do token derivado é persistido em `token_hash`.
- Argon2id: `memory-kib=65536`, `iterations=3`, `parallelism=1`, salt 16 bytes, hash 32 bytes; formato PHC-like.
- Rotação de chaves: procedimento formal e testes de rotação ainda pendentes; `chave_versao` já é persistida em `usuario_totp`.
- Pendências (fora desta etapa ou bloqueadas): lista de senhas comprometidas, transporte SMTP real, textos/base legal de consentimento e procedimento de emergência documentado do único administrador.

**Exceção temporária (CHG-008):** em desenvolvimento, o 2FA do painel está desativado por `VIVALEVE_EXIGIR_2FA_PAINEL=false`. Pendente de reativação; proibido em `prod`/`hml` (a API não inicia).
