# 06 — ETAPAS DE EXECUÇÃO E CRITÉRIOS DE ACEITE

## 1. Protocolo antes de cada tarefa

1. Ler `VIVALEVE_MASTER.md`.
2. Identificar os documentos diretamente relacionados à tarefa.
3. Inspecionar o repositório e o estado atual.
4. Identificar requisitos, dependências e critérios de aceite.
5. Não modificar escopo ou decisões sem autorização.
6. Implementar em alterações pequenas e verificáveis.
7. Executar testes pertinentes.
8. Registrar resultado e atualizar o documento especializado e `CONTROLE_ALTERACOES.md`.

Não anexar ou reler todos os documentos a cada tarefa; consultar apenas os necessários, inclusive documentos adicionais quando houver impacto transversal.

## 2. Etapa 00 — preparação do ambiente

- Diagnosticar Windows e ferramentas instaladas.
- Verificar JDK 21, Node, pnpm e MariaDB.
- Não instalar, remover ou alterar serviços sem autorização.
- Criar repositório/estrutura sem sobrescrever código existente.
- Preparar variáveis de ambiente e `.gitignore`.
- Documentar comandos reais e testados.

## 3. Etapa 01 — identidade e fundação

Escopo:
- estrutura do projeto e CI sem Docker;
- usuário e papéis;
- perfil pessoal mínimo;
- ativação e recuperação;
- convites de equipe;
- autenticação;
- sessões app/painel independentes;
- 2FA para equipe;
- auditoria de segurança;
- consentimentos versionados;
- outbox para mensagens;
- componente de criptografia;
- scripts locais e documentação.

Não implementar nesta etapa:
- quiz completo;
- leads e campanhas;
- catálogo comercial completo;
- Asaas e pagamentos;
- alimentos/receitas;
- motor nutricional;
- geração de planos;
- diário/progresso;
- B2B.

## 4. Entregáveis da Etapa 01

- diagnóstico do repositório;
- arquivos criados/modificados;
- migrations Flyway;
- dicionário de dados;
- diagrama ER;
- matriz de papéis/permissões;
- contratos OpenAPI;
- descrição e evidência dos cookies/sessões;
- testes executados;
- instruções Windows;
- pendências e riscos separados por responsabilidade.

## 5. Testes mínimos

- cadastro/criação interna idempotente;
- e-mail duplicado e normalização;
- hash de senha;
- ativação e recuperação com token expirado/reutilizado;
- autorização por proprietário;
- papéis e convites;
- acesso do nutricionista somente a casos atribuídos;
- login simultâneo app/painel;
- logout/expiração/revogação independentes;
- rejeição cruzada de cookies;
- 2FA e anti-replay;
- bootstrap único;
- outbox com falha e reprocessamento;
- consentimento e versão exata;
- migrations em banco vazio e atualização sequencial;
- banco indisponível fail-closed (sessão JDBC);
- logs sem segredos.

Testes de navegador real são obrigatórios para cookies, CORS e CSRF. Testes de integração usam MariaDB real, sem Testcontainers.

## 6. Critérios de conclusão

Não declarar concluído sem:
- build reproduzível;
- migrations aplicadas;
- testes relevantes passando;
- evidências dos fluxos críticos;
- documentação atualizada;
- lista de implementado/parcial/não implementado/bloqueado;
- ausência de defeito crítico conhecido sem mitigação.

## 7. Etapas posteriores

As próximas etapas serão detalhadas antes de sua execução:
- quiz, aquisição e conversão;
- comercial, assinaturas e pagamentos;
- base nutricional;
- motor e geração de planos;
- acompanhamento;
- administração e operação;
- preparação e publicação Linux.

Não iniciar uma etapa futura apenas porque ela aparece nesta lista.

## 8. Evidências da Etapa 01 (implementação inicial, 2026-12-25)

### 8.1 Diagnóstico real do ambiente Windows

- JDK 21 em `C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot`; `java -version` padrão do PATH aponta para `25.0.4.1`, portanto todo comando Maven/Java define `$env:JAVA_HOME` explicitamente.
- Maven Wrapper `api/mvnw.cmd` fixado em `3.9.9`; Maven auxiliar em `C:\maven\apache-maven-3.9.9\bin\mvn.cmd`.
- Node `v24.22.1`; `corepack 0.36.0`; `corepack pnpm --version` → `12.30.1`; `pnpm` não está no PATH, então os comandos usam `corepack pnpm`.
- MariaDB `10.4.32-MariaDB` em execução via XAMPP, porta `3307`, banco `vivaleve` (inicialmente vazio), usuário local `root` sem senha; `.env` já aponta `DB_URL=jdbc:mariadb://127.0.0.1:3307`. A porta difere do padrão `3306` documentado em `COMANDOS.md`.
- Redis removido do projeto (CHG-003); não é mais pré-requisito.

### 8.2 Comandos executados e resultados

| Comando | Resultado |
|---|---|
| `$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot"; .\mvnw.cmd -batch-mode clean test package` (em `api/`) | `BUILD SUCCESS`; 66 fontes main, 6 classes de teste, 17 testes JUnit, 0 falhas; `target/vivaleve-api-0.1.0.jar` gerado |
| `corepack pnpm install` (raiz) | `Done`; `pnpm-lock.yaml` gerado com `pnpm v12.30.1` |
| `corepack pnpm -r typecheck` | `apps/app` e `apps/painel`: `Done` |
| `corepack pnpm -r test` | 2 arquivos, 2 testes (`vitest 5.1.2`), 0 falhas |
| `corepack pnpm -r build` | `dist/` gerado nos dois apps (`vite 8.4.6`, `tailwindcss 4.3.5`) |
| `mysql -h 127.0.0.1 -P 3307 -u root vivaleve < V1__identidade_fundacao.sql` (via pipeline PowerShell) | 15 tabelas criadas |
| Inicialização do JAR com `DB_URL` para `3307/vivaleve`, `spring.datasource.username=root` e `VIVALEVE_CRYPTO_KEY` Base64/32 bytes | Flyway `Successfully applied 1 migration ... now at version v1`; `ddl-auto: validate` aprovado após alinhar colunas `CHAR(36)`/`CHAR(64)` nas entidades; `Started VivaleveApplication` |
| `GET /actuator/health` com MariaDB e sessões JDBC (25/12/2026) | `200 {"status":"UP"}`; migração V2 aplicada; CSRF + sessão persistida entre requisições; cookie do app em `/painel/auth/me` → `403` |

### 8.3 Implementado

- Etapa 00: estrutura raiz, `.gitignore`, `.gitattributes`, `package.json`/`pnpm-workspace.yaml`, `.github/workflows/ci.yml` sem Docker, `api/pom.xml`, Maven Wrapper 3.9.9.
- Etapa 01 backend: `V1__identidade_fundacao.sql`, entidades/repositórios, Argon2id, AES-256-GCM, TOTP, tokens de uso único com hash, convites, bootstrap único, consentimentos versionados, auditoria, outbox com backoff, rate limit em `taxa_limite` (MariaDB), sessões Spring Session JDBC, CSRF por sessão, cookies separados `__Host-VivaApp`/`__Host-VivaPainel`, filtros de contexto/2FA/fail-closed, controllers app/painel.
- Etapa 01 frontends: `apps/app` (login, sessão `/app/auth/me`, saída) e `apps/painel` (login, configuração/validação 2FA, exibição única de códigos de recuperação, saída), ambos com proxy Vite para `8091` e TLS opcional via `VITALEVE_TLS_CERT`/`VITALEVE_TLS_KEY`.

### 8.4 Parcial, pendente e bloqueado

- Desbloqueado pela remoção do Redis, ainda não executado como teste automatizado: testes de integração com sessões reais, login simultâneo app/painel, independência de logout/expiração, rejeição cruzada de cookies, CSRF em requisições reais, rate limit, bootstrap/2FA end-to-end.
- Bloqueado por ausência de TLS local (cookies `__Host-` exigem `Secure`): testes de navegador real obrigatórios para cookies `__Host-`, CORS e CSRF.
- Pendente de validação jurídica: textos e bases legais de `consentimento_texto`; nenhum texto semântico inserido.
- Pendente de infraestrutura: transporte SMTP real (`MensagemTransporte` padrão lança erro; `vivaleve.outbox.habilitado=false`); `VIVALEVE_CRYPTO_KEY` e `VIVALEVE_BOOTSTRAP_TOKEN_HASH` não estão definidos no `.env` atual; `DB_PORT` efetivo é `3307`, não `3306`.
- Pendente de segurança: lista de senhas comprometidas, procedimento formal de rotação de chaves e procedimento de emergência do único administrador.
- Documentação técnica: contrato OpenAPI 3.1 gerado em `docs/openapi/etapa01.yaml`; progresso real de migrations em atualização sequencial permanece limitado a V1.
- CI: `.github/workflows/ci.yml` ainda não executado em runner; verificar permissão de execução de `api/mvnw` em Linux.
- Primeiro admin criado em 25/12/2026 (`admin@vivaleve.local`); login e sessão do painel verificados pela API; 2FA ainda não configurado (CHG-007).
- Resolvido (CHG-014): 2FA do painel reativado, com QR code; falta o teste no navegador pelo responsável.
- Defeito menor: método HTTP não suportado (ex.: `GET /painel/convites`) responde `500` em vez de `405`.
- Corrigido em 25/12/2026: `Fator2ObrigatorioFilter` bloqueava `/painel/auth/login` (e bootstrap/aceite de convite) quando o navegador já tinha sessão com 2FA pendente; essas rotas de entrada agora são liberadas pelo filtro.

## 9. Etapa 02 — Quiz público, aquisição e conversão (especificação)

**Autorização:** MASTER §5 (CHG-005). **Requisito base:** quiz público (01, princípio 8; CHG-004).
**Status:** aprovada e parcialmente implementada (CHG-009; ver 9.11 e 9.12). Itens marcados **PENDENTE DE CONFIRMAÇÃO** não podem ser implementados.

### 9.1 Referência visual e limites de uso

As 51 telas em `quiz/` são capturas de um produto de terceiro (marca "Eatr"). Servem **somente como referência de fluxo e tipo de pergunta**. É proibido reproduzir:
- marca, nome, logotipo, ilustrações, fotos e textos dessas telas;
- depoimentos, fotos de antes/depois e avaliações (telas 9, 46, 49, 50);
- estatísticas de terceiros ou não comprovadas: "82% dos usuários", "98%/94%/89%", "78%", "1,2 milhão" (telas 13, 36, 42, 46);
- promessas de funcionalidades fora do MVP: scanner/contador com IA, programa de exercícios (telas 22, 48, 50);
- cronômetro de oferta, preço "de/por", trial de 1 semana, garantia de 30 dias e meios de pagamento (telas 47–52): pertencem à etapa comercial, ainda não autorizada.

Ilustrações, textos e identidade visual serão próprios do Vivaleve.

### 9.2 Escopo da etapa

Atualização autorizada em 28/12/2026 (CHG-048): registrar exibição, cliques sem valor de resposta e resposta confirmada por etapa da sessão do quiz; relatório agregado no painel com início, conclusão, última etapa e possível abandono após 30 minutos sem atividade. Identificador técnico da sessão, sem IP/e-mail/respostas nos eventos; retenção herdada da sessão (7 dias, exclusão em cascata). Dados anteriores à implantação não serão apresentados como visualizações conhecidas. Perguntas condicionais não implicam uma sequência linear. A medição não identifica pessoas e não exige e-mail.

Implementado e publicado em 28/12/2026: `POST /app/quiz/sessoes/atual/navegacao`, `GET /painel/quiz/navegacao`, V15 e seção “Onde os visitantes param no quiz” no painel da equipe. Testes: 55 JUnit aprovados, builds app/painel aprovados; teste real local e remoto confirmou deduplicação, cliques sem e-mail, marcação de resposta e proteção do relatório; consulta real do relatório validada no MariaDB local. Banco local atualizado sem apagar dados. Backup remoto anterior em `/root/vivaleve-instalacao/navegacao-20261228-102835/`.

Incluído:
- motor de quiz versionado (estrutura, telas, perguntas, opções, condições de exibição);
- sessão anônima do quiz, salvamento a cada resposta e retomada;
- tela de consentimento para dados de saúde antes das perguntas de saúde, usando `consentimento` com sessão anônima (Etapa 01);
- captura de e-mail (lead) com consentimento de marketing separado e opcional;
- telas informativas próprias (sem estatísticas inventadas);
- limite de requisições por IP/sessão em `taxa_limite`;
- rotas públicas no `app` e na API.

Excluído (outras etapas): prévia com previsão de peso/data, oferta, preços, checkout, criação de conta, Asaas, cálculo nutricional, edição do quiz pelo painel.

### 9.3 Fluxo

```
Abertura → [idade: PENDENTE 9.6-1] → Perguntas gerais (objetivo, hábitos, preferências, rotina)
→ Consentimento de dados de saúde → Perguntas de saúde (altura, peso, peso desejado, sono, água…)
→ [triagem clínica: PENDENTE 9.6-4] → E-mail → Conclusão ("seu plano será preparado")
→ [prévia: PENDENTE 9.6-2] → [oferta/checkout: etapa comercial]
```

Sem consentimento de saúde: o quiz termina, as respostas gerais são descartadas e nada de saúde é coletado.

### 9.4 Perguntas (derivadas das telas, com ajustes)

| # | Tela ref. | Bloco | Pergunta | Tipo | Ajuste obrigatório |
|---|---|---|---|---|---|
| 1 | 1 | Geral | Sexo para o cálculo nutricional (masculino/feminino) | única | Substitui "gênero"; explicar que serve só ao cálculo. **Remover** o aceite implícito de Termos/Privacidade no clique: os documentos são apenas linkados |
| 2 | 2 | Geral | Idade | — | Ver 9.6-1 (faixas da tela não servem para cálculo nem para bloquear menores) |
| 3 | 3 | Geral | O que você quer alcançar? | múltipla | — |
| 4 | 4 | Geral | Qual opção mais se parece com você hoje? | única | **PENDENTE 9.6-5** (ilustrações e rótulos corporais) |
| 5 | 5 | Geral | Qual corpo representa seu objetivo? | única | **PENDENTE 9.6-5** |
| 6 | 10 | Geral | Como seu peso costuma variar? | única | — |
| 7 | 11 | Geral | Fatores que contribuíram para o ganho de peso | múltipla | Incluir "Nenhum" exclusivo |
| 8 | 12 | Geral | Última vez na melhor forma | única | — |
| 9 | 14 | Hábitos | Quantas refeições por dia (2–5) | única | Valor usado depois na montagem do plano |
| 10 | 15 | Hábitos | O que come no almoço/jantar | múltipla | — |
| 11 | 16 | Hábitos | Habilidade culinária | única | — |
| 12 | 17 | Hábitos | Tempo para cozinhar por dia | única | — |
| 13 | 19 | Hábitos | Como descreve seus hábitos alimentares | única | — |
| 14 | 20 | Hábitos | Alimentos que mais sente vontade | múltipla | "Nenhuma" exclusiva |
| 15 | 21 | Hábitos | Acompanha calorias ou macros? | única | — |
| 16 | 23 | Hábitos | Onde costuma fazer as refeições | única | — |
| 17 | 25/27 | Hábitos | Escala 1–5 de identificação com afirmações | escala | Textos próprios |
| 18 | 29 | Rotina | Nível de atividade física (5 níveis) | única | Mapeia para fator de atividade (regra clínica pendente) |
| 19 | 30 | Rotina | Como se sente após subir escadas | única | — |
| 20 | 31 | Rotina | Rotina de trabalho | única | — |
| 21 | 32 | Rotina | Dia típico | única | — |
| 22 | 33 | Rotina | Níveis de energia | única | — |
| 23 | 37 | Preferências | Tipo de alimentação | única | — |
| 24 | 39 | Preferências | Restrições alimentares | múltipla | "Nenhuma" exclusiva. **Separar alergia de preferência** (alergia = exclusão absoluta) — texto **PENDENTE 9.6-4** |
| 25 | 40 | Preferências | Culinárias preferidas | múltipla | Revisar lista para o público brasileiro |
| 26 | 41 | Preferências | Tipos de prato preferidos | múltipla | — |
| 27 | 43 | Motivação | Evento importante chegando | única | — |
| 28 | 44 | Motivação | Data do evento | data | Opcional ("Pular") |
| — | — | — | **Consentimento de dados de saúde** | tela | Antes da pergunta 29 |
| 29 | 6 | Saúde | Altura (cm) | número | Só unidades métricas no MVP; faixa 120–230 cm |
| 30 | 7 | Saúde | Peso atual (kg) | número | Faixa 30–300 kg; IMC calculado no backend. **Corrigir** o texto da tela, que mostrava "IMC 0 … sobrepeso" fixo |
| 31 | 8 | Saúde | Peso desejado (kg) | número | Mostra só a variação percentual; limites clínicos **PENDENTE 9.6-4** |
| 32 | 34 | Saúde | Horas de sono | única | — |
| 33 | 35 | Saúde | Água por dia | única | — |
| 34 | 24 | Saúde | Hábitos com dificuldade (comer por emoção, beliscar à noite, pular refeições…) | múltipla | Pode indicar risco de transtorno alimentar: tratamento **PENDENTE 9.6-4** |
| 35 | 47 | Contato | E-mail | texto | Ver 9.5 |

Telas informativas próprias podem ficar entre os blocos (equivalentes às telas 13, 18, 26, 28, 42), sem estatísticas ou promessas não comprovadas.

### 9.5 Regras

| Tema | Regra |
|---|---|
| Acesso | Sem login, sem conta. Rotas `/app/quiz/**` liberadas na cadeia do `app` |
| Sessão do quiz | Cookie próprio `__Host-VivaQuiz` (token aleatório; banco guarda só o hash), independente da sessão de login. Retomada pelo mesmo navegador |
| Salvamento | Cada resposta é gravada no backend na hora; voltar e alterar é permitido; validação de tipo e faixa no backend |
| Condições | Exibição condicional de telas por respostas anteriores (ex.: data do evento só se houver evento); avaliada no backend |
| Opção exclusiva | "Nenhum/Nenhuma" desmarca as demais |
| Consentimento de saúde | Texto versionado em `consentimento_texto` (finalidade `dados_saude`), registrado em `consentimento` com `sessao_anonima_id`; vinculado à conta depois via `consentimento_vinculo` |
| E-mail | Normalizado; não cria conta; não revela se já existe conta. Consentimento de marketing separado, desmarcado por padrão |
| Proteção | Limite de requisições por IP e por sessão (`taxa_limite`); anti-robô **PENDENTE 9.6-6** |
| Logs | Nunca registrar respostas de saúde nem e-mail em claro |
| Versão | Respostas gravadas com a versão do quiz; versão publicada é imutável |

### 9.6 PENDENTE DE CONFIRMAÇÃO

1. **Idade e menores.** Confirmar se o produto é restrito a maiores de 18 anos (04 §9 deixa condicional). Proposta: data de nascimento como primeira pergunta, idade calculada no backend; menor de 18 encerra o quiz antes de qualquer dado de saúde e a sessão é apagada.
2. **Prévia.** O que aparece antes da compra (01 §6, 05 §2). As telas mostram previsão de peso e data (tela 45), que depende de regras clínicas ainda não aprovadas.
3. **Retenção.** Prazo de guarda de sessões anônimas sem e-mail e de leads sem compra, e o que é apagado.
4. **Triagem e limites clínicos.** Perguntas de gestação/lactação, doenças, medicamentos e transtornos alimentares; faixas de peso desejado; separação alergia × preferência. Exige validação de nutricionista.
5. **Imagens corporais (perguntas 4 e 5).** Rótulos como "plus size"/"acima do peso" e corpos idealizados podem ser estigmatizantes. Decidir se ficam, com que ilustrações e textos.
6. **Anti-robô.** Usar Cloudflare Turnstile ou só limite de requisições.
7. **Textos jurídicos.** Termos de Uso, Aviso de Privacidade e texto do consentimento de saúde (validação jurídica).

### 9.7 Modelo de dados (candidato; confirmar no dicionário antes de aprovar)

`quiz`, `quiz_versao`, `quiz_tela`, `quiz_pergunta`, `quiz_opcao`, `quiz_sessao` (token_hash, versão, estado `em_andamento`/`concluida`/`encerrada_sem_consentimento`/`expirada`, criado/atualizado/expira), `quiz_resposta` (sessão, pergunta, valor; respostas de saúde cifradas com o componente da Etapa 01), `lead` (e-mail normalizado cifrado + índice HMAC, sessão de origem, consentimento de marketing). Conteúdo inicial por migração Flyway (seed).

### 9.8 API (candidata)

| Método e rota | Função |
|---|---|
| `GET /app/quiz/atual` | Estrutura da versão publicada |
| `POST /app/quiz/sessoes` | Cria sessão anônima e o cookie `__Host-VivaQuiz` |
| `GET /app/quiz/sessoes/atual` | Retoma: respostas e próxima tela |
| `PUT /app/quiz/sessoes/atual/respostas/{codigo}` | Grava ou altera uma resposta |
| `POST /app/quiz/sessoes/atual/consentimento-saude` | Aceita ou recusa |
| `POST /app/quiz/sessoes/atual/email` | Registra o lead |
| `POST /app/quiz/sessoes/atual/concluir` | Encerra o quiz |

Todas com CSRF e limite de requisições.

### 9.9 Testes mínimos

- quiz acessível sem login; rota protegida continua exigindo login;
- sessão criada, retomada e isolada (uma sessão não lê outra);
- resposta inválida, fora de faixa ou de pergunta inexistente rejeitada no backend;
- opção exclusiva e condições de exibição;
- nenhuma pergunta de saúde acessível sem consentimento; recusa descarta respostas gerais;
- consentimento grava a versão exata do texto;
- e-mail não cria conta nem revela conta existente; marketing desmarcado por padrão;
- limite de requisições retorna 429;
- logs sem respostas de saúde ou e-mail;
- respostas de saúde cifradas em repouso;
- migrations em banco vazio e sobre a V2;
- fluxo completo no navegador real (app em 5173).

### 9.10 Critérios de conclusão

Os mesmos da seção 6, mais: nenhum item da 9.6 implementado sem confirmação registrada em `CONTROLE_ALTERACOES.md`, e nenhum elemento proibido da 9.1 presente nas telas.

### 9.11 Decisões confirmadas (CHG-009, 25/12/2026)

| Pendência | Decisão |
|---|---|
| 9.6-1 Idade | **Só maiores de 18.** Data de nascimento é a 1ª pergunta; idade calculada no backend (fuso `America/Sao_Paulo`); menor encerra o quiz na hora, a sessão é apagada e só um contador anônimo (`quiz_contador`) é incrementado |
| 9.6-3 Retenção | **7 dias para quem não assina** (`VIVALEVE_QUIZ_RETENCAO_DIAS`), com ou sem e-mail; limpeza automática de hora em hora. Quem assina tem as respostas transferidas para `perfil_nutricional` (CHG-018) |
| 9.6-5 Imagens corporais | **Mantidas só com texto**, rótulos neutros ("Mais magro(a)", "Porte médio", "Um pouco acima do peso", "Bem acima do peso") |
| 9.6-6 Anti-robô | **Só limite de requisições** (`taxa_limite`): 30 sessões, 300 leituras e 200 escritas por IP a cada 15 min |

Continuam pendentes: 9.6-2 (prévia), 9.6-4 (triagem e limites clínicos) e 9.6-7 (textos jurídicos — o consentimento de saúde está publicado como **RASCUNHO** e precisa de validação antes da produção).

### 9.12 Implementado (25/12/2026)

- Migração `V3__quiz_publico.sql`: `quiz_versao`, `quiz_pergunta`, `quiz_opcao`, `quiz_sessao`, `quiz_resposta` (valor sempre cifrado com AES-256-GCM e AAD por sessão e pergunta), `quiz_lead` (e-mail cifrado + índice HMAC), `quiz_contador`; seed com 35 perguntas e o texto de consentimento `dados_saude` v1 (rascunho).
- Backend `com.vivaleve.quiz`: `QuizService` e `QuizController` com as rotas da 9.8, liberadas sem login em `/app/quiz/**`, com CSRF. Cookie próprio `__Host-VivaQuiz` (em dev, `VivaQuiz` via `COOKIE_QUIZ`).
- Regras: próxima etapa calculada no backend; perguntas de saúde bloqueadas (409) até o consentimento; recusa apaga as respostas e encerra; opção exclusiva; exibição condicional (data do evento); validação de tipo e faixa; IMC calculado no backend.
- Consentimento anônimo deixa de passar pela auditoria (o registro em `consentimento` é a evidência), contornando o defeito de auditoria sem usuário.
- Frontend `apps/app`: `/` é o quiz; `/entrar` é o login do assinante.
- Evidências: `mvnw clean package` 24/24 (6 novos testes de validação e idade); fluxo completo via HTTPS pelo proxy (35 respostas → consentimento → e-mail → `concluida`); exclusiva combinada `400`; escala fora da faixa `400`; saúde antes do consentimento `409`; menor de 18 → `encerrado_menor_idade` e sessão `404`; recusa → `encerrada_sem_consentimento` sem respostas; valores cifrados no banco; nenhum e-mail ou peso no log; `tsc` e `vitest` do app sem erros.
- Não executado: teste no navegador pela pessoa responsável; testes de integração automatizados com MariaDB.

## 10. Etapa 03 — Motor nutricional e plano alimentar (especificação)

**Status:** implementada em modo de teste (CHG-021); validação clínica pendente. Itens **PENDENTE DE CONFIRMAÇÃO** não podem ser implementados; regras clínicas só entram em produção depois de validadas por nutricionista habilitado (registro em `CONTROLE_ALTERACOES.md`).

**Origem das regras clínicas abaixo:** PLANO_DEV v1.3 (25/12/2026, arquivo não mais presente na raiz). Ficam registradas como **proposta**, não como decisão.

### 10.1 Objetivo

Entregar ao assinante o que a oferta promete: metas calculadas, plano alimentar com receitas, lista de compras, diário alimentar e progresso. Sem esta etapa em produção, **nenhuma venda é aberta ao público**.

### 10.2 Subetapas e dependências

| Subetapa | Entrega | Depende de |
|---|---|---|
| 3A — Perfil nutricional (**implementada**, CHG-018) | Respostas do quiz copiadas para `perfil_nutricional` (cifrado) na ativação da assinatura, antes da retenção de 7 dias apagar o quiz; edição pelo assinante | Ligar checkout à sessão do quiz (`assinatura.quiz_sessao_public_id`, hoje nulo) |
| 3B — Base nutricional (**TACO importada**, CHG-019; receitas pendentes) | Alimentos (TACO), nutrientes por 100 g, alérgenos, medidas caseiras; receitas com ingredientes, rendimento e nutrição por porção calculada | Arquivo da TACO (fonte e versão); receitas revisadas por nutricionista |
| 3C — Motor clínico | Validação de entrada, triagem de risco, cálculo de metas, travas, verificação de viabilidade | Regras validadas (10.4–10.6) |
| 3D — Plano alimentar | Montagem determinística, validação final, snapshot imutável, lista de compras | 3B + 3C |
| 3E — Revisão profissional | Fila de casos para nutricionista (aprovar/ajustar/recusar) | Nutricionista contratado; papel `nutricionista` já existe |
| 3F — Acompanhamento (**implementada em modo de teste**, CHG-022) | Diário alimentar, métricas (água, sono, passos), avaliação corporal, gráficos de progresso | 3A |

### 10.3 Princípios (já estabelecidos)

- Fórmulas e travas no **código**, com testes; parâmetros (fatores, limites) no **banco**, só dentro de faixas definidas no código; alteração clínica exige nova versão, justificativa e aprovação de nutricionista.
- Em conflito entre travas, **prevalece o lado seguro**; se não houver combinação viável, o motor **não flexibiliza** nenhuma trava: interrompe e encaminha ao nutricionista.
- Cada geração guarda **snapshot imutável** dos dados usados (receitas, nutrientes, parâmetros); planos anteriores nunca são sobrescritos.
- Geração fora da requisição HTTP (outbox/worker), idempotente.
- Linguagem e cores de acolhimento (CHG-012): sem vermelho em peso/calorias, sem culpa, sem comemorar perda de peso com destaque.

### 10.4 Proposta — triagem de risco (PENDENTE DE CONFIRMAÇÃO)

| Condição | Ação |
|---|---|
| Gestante, lactante | Bloquear geração automática → nutricionista |
| Diabetes, doença renal/hepática/cardíaca, insulina, anticoagulante | Exigir aprovação do nutricionista |
| IMC < 18,5 com objetivo de perder peso | Bloquear déficit (plano de manutenção) |
| Sinais de transtorno alimentar | Bloquear déficit + mensagem de apoio |
| Meta com IMC final < 18,5 | Ajustar meta para IMC 18,5 |
| Perda desejada > 1% do peso/semana | Estender o prazo |

Exige perguntas de triagem que ainda **não existem no quiz** (06 §9.6-4).

### 10.5 Proposta — fórmulas (PENDENTE DE CONFIRMAÇÃO)

| Cálculo | Fórmula |
|---|---|
| TMB (Mifflin-St Jeor) | `10×peso + 6,25×altura − 5×idade + s`, `s = +5` (masculino) / `−161` (feminino) |
| Gasto diário | TMB × fator de atividade (1,2 / 1,375 / 1,55 / 1,725 / 1,9), mapeado da pergunta `nivel_atividade` |
| IMC | peso ÷ altura² (m) |
| Meta de água | 35 ml × peso (kg) |

### 10.6 Proposta — travas (PENDENTE DE CONFIRMAÇÃO)

| Item | Limite |
|---|---|
| Déficit | máx. 20% do gasto diário **e** perda máx. de 1% do peso/semana |
| Superávit | máx. 10% |
| Piso calórico | ≥ 1.200 kcal (feminino), ≥ 1.500 kcal (masculino), e ≥ TMB |
| Proteína | 1,2–2,0 g/kg (até 2,2 g/kg para ganho de massa) |
| Gordura | ≥ 20% das kcal e ≥ 0,6 g/kg |
| Carboidrato | restante, ≥ 130 g/dia |
| Fibra | 25–35 g/dia |
| Sódio | < 2.000 mg/dia |
| Açúcar livre | < 10% das kcal |

### 10.7 Proposta — montagem do plano (PENDENTE DE CONFIRMAÇÃO)

**Abordagem aprovada (CHG-019; ciclo de 12 semanas exibido por semana, CHG-025):** geração automática e determinística, **sem IA generativa**. A montagem é um problema de otimização resolvido no backend com Google OR-Tools (CP-SAT, Java): variáveis = receita e porção (0,5× a 2×, passos de 0,25) por refeição e dia; restrições = as travas abaixo; objetivo = aproximar das metas e preferir as culinárias e pratos marcados no quiz. Mesmos dados → mesmo plano; sem solução viável → o resolvedor informa e o caso vai ao nutricionista (nenhuma trava é afrouxada). Geração em segundo plano após a confirmação do pagamento; validação final por código independente; snapshot imutável.

- Número de refeições = pergunta `refeicoes_dia`; % de kcal por refeição em tabela de distribuição.
- Alergia = exclusão absoluta, verificada em cada ingrediente; filtros de tipo de alimentação, tempo de preparo e habilidade conforme o quiz.
- Receita sem nutrientes completos não entra no plano automático.
- Ajuste de porções até ±5% nas kcal e ±10% nos macros por dia; mesma receita no máximo 2× por semana e nunca na mesma refeição em dias seguidos.
- Validação final independente (kcal, macros, alérgenos, piso, proteína, fibra, sódio, açúcar); reprovado → nutricionista.
- Liberação sem risco com o aviso "orientação geral, não substitui acompanhamento com nutricionista".

### 10.8 O que pode ser feito antes da validação clínica

Estrutura de dados, importação e validação automática da TACO, cadastro de receitas pelo painel, motor com parâmetros no banco e testes unitários das fórmulas e travas **propostas**, ambiente de revisão para o nutricionista conferir os resultados. Nada disso é exibido ao assinante como orientação até a validação.

### 10.9 PENDENTE DE CONFIRMAÇÃO

1. Contratação do nutricionista responsável (validação das regras e revisão de casos).
2. Validação das propostas 10.4 a 10.7.
3. Arquivo da TACO (edição e formato) e licença de uso.
4. Origem das receitas iniciais (150–200, com nutrientes completos) e quem as revisa.
5. Perguntas de triagem clínica a acrescentar ao quiz.
6. Parecer jurídico/CRN sobre plano alimentar gerado automaticamente.
7. Ordem de execução das subetapas (proposta: 3A → 3B → 3C → 3D → 3F, com 3E em paralelo).

## 11. Implantação no Plesk — 2026-12-27 (CHG-046)

- Aplicativo: `https://vivaleve.systemmachine.com.br/`; equipe: `https://vivaleve.systemmachine.com.br/equipe/`.
- Frontends na raiz de documentos do domínio, dono `root1`; backend em `/opt/vivaleve/api/vivaleve-api.jar`, serviço systemd `vivaleve-api`, usuário de serviço `vivaleve`. Proxy reverso nas configurações adicionais Apache do domínio no Plesk.
- Banco existente `plataforma_fitness` em `127.0.0.1:3306`; nenhuma migração pendente, 22 usuários e 17 perfis preservados. Sessões da implantação em tabelas próprias `VIVALEVE_SESSION*`, sem renomear tabelas existentes.
- Configuração protegida em `/etc/vivaleve/vivaleve.env`. Perfil `hml`, pagamentos sandbox; e-mail e liberação nutricional permanecem pendentes. Backups e configurações anteriores em `/root/vivaleve-instalacao/antes-instalacao/`; backup diário em `/opt/vivaleve/backup/`, restauração pendente de teste.
- Testes de implantação: API saudável, frontends/assets e quiz com HTTP 200, CSRF dos dois contextos funcionando e cookies Secure distintos. Login e checkout completo pendentes de validação funcional pelo usuário.
- Atualização visual CHG-047: quiz com verde esmeralda, fundo menta/pêssego e cartões com seleção e foco mais visíveis. Build local aprovado e frontend publicado em 27/12/2026; assets, painel e APIs com HTTP 200. Backup visual anterior guardado fora da raiz pública.
