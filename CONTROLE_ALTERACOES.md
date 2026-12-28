# CONTROLE DE ALTERAÇÕES — VIVALEVE

Este arquivo registra mudanças aprovadas. Não é um segundo planejamento e não substitui os documentos especializados.

## Regras

Cada alteração deve registrar:
- identificador;
- data;
- origem;
- motivo;
- documentos afetados;
- decisão (aprovada/rejeitada/adiada);
- responsável pela aprovação;
- implementação e testes relacionados.

Não registrar sugestões não aprovadas como decisões.

## Registro inicial

| ID | Data | Alteração | Documentos afetados | Status |
|---|---|---|---|---|
| CHG-001 | 2026-12-25 | Definida estrutura documental modular com MASTER e documentos especializados | Todos | Aprovada pelo responsável |
| CHG-002 | 2026-12-25 | Desenvolvimento local Windows com MariaDB, sem Docker; publicação futura Linux convencional | 02, 06, COMANDOS | Aprovada pelo responsável |
| CHG-003 | 2026-12-25 | Execução da Etapa 01 (fundação e identidade): esquema V1, backend Spring Boot, frontends app/painel, documentação de implementação e evidências parciais | 02, 03, 04, 06, COMANDOS | Execução conforme aprovação prévia da Etapa 01; não declara conclusão enquanto persistirem bloqueios listados em 06 §8.4 |

### CHG-003 — Execução inicial da Etapa 01
- Data: 2026-12-25
- Origem: comando operacional `CONSULTE A DOCUMENTAÇÃO MASTER` + `06_EXECUCAO.md` §3/§4
- Motivo: avançar a fundação e identidade sem alterar escopo/decisões aprovadas
- Documentos afetados: `03_BANCO_DADOS.md` (dicionário/ER), `04_SEGURANCA.md` (matriz/cookies/contratos/cripto), `06_EXECUCAO.md` (evidências), `COMANDOS.md` (comandos reais), `CONTROLE_ALTERACOES.md`
- Decisão: implementação executada dentro da Etapa 01 aprovada; nenhuma nova decisão de produto/clínica/financeira/jurídica
- Aprovado por: decisões prévias CHG-001/CHG-002 e diretriz da Etapa 01 em `06_EXECUCAO.md`
- Implementação: `api/` (66 fontes main, 6 classes de teste, `V1__identidade_fundacao.sql`), `apps/app`, `apps/painel`, raiz workspace/CI; colunas `CHAR(36)`/`CHAR(64)` alinhadas entre migration e entidades após `ddl-auto: validate`
- Testes/evidências: 17 testes JUnit + 2 testes Vitest passando; Flyway v1 aplicado e `ddl-auto: validate` aprovado em MariaDB `10.4.32`; `503 SESSAO_INDISPONIVEL` confirmado sem Redis; bloqueios de integração/browser e pendências registrados em `06_EXECUCAO.md` §8.4

## Modelo para novas entradas

```text
### CHG-XXX — Título
- Data:
- Origem:
- Motivo:
- Documentos afetados:
- Decisão:
- Aprovado por:
- Implementação:
- Testes/evidências:
```

## Regra de congelamento

Não reabrir decisões por preferência ou melhoria hipotética. Reabrir somente por erro comprovado, falha reproduzível, vulnerabilidade, conflito com requisito aprovado, obrigação legal/profissional, limitação técnica demonstrada ou mudança explícita de escopo.

### CHG-003 — Remoção do Redis
- Data: 2026-12-25
- Origem: decisão do responsável ("não use redis")
- Motivo: Redis local era provisório (binário em pasta temporária), com senha divergente do `.env`, e derrubava o health check
- Documentos afetados: MASTER, 02, 03, 04, 06, COMANDOS, `docs/openapi/etapa01.yaml`
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: `spring-session-data-redis` e `spring-boot-starter-data-redis` → `spring-session-jdbc`; migração `V2__sessao_jdbc_taxa_limite.sql` (`SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES`, `taxa_limite`); `TaxaLimiteService` em JDBC; `RedisDisponibilidadeFilter` → `SessaoDisponibilidadeFilter` (fail-closed pelo MariaDB)
- Testes/evidências: `mvnw clean test` 18/18; health `UP`; V2 aplicada; sessão e CSRF persistidos entre requisições; contador de tentativas no banco; cookie do app rejeitado no painel (403)

### CHG-004 — Quiz público
- Data: 2026-12-25
- Origem: decisão do responsável ("o quiz deve ser público")
- Motivo: o visitante precisa conhecer o valor do produto antes de contratar (01, princípio 1; `preview`)
- Documentos afetados: 01
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: pendente — etapa "quiz, aquisição e conversão" ainda não especificada nem autorizada (06 §7)
- Testes/evidências: —

### CHG-005 — Autorização da etapa do quiz
- Data: 2026-12-25
- Origem: decisão do responsável ("mude o master com essa autorização")
- Motivo: o quiz público (CHG-004) precisa de etapa autorizada para ser especificado e implementado
- Documentos afetados: MASTER (§3 e §5)
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: especificação a registrar em `06_EXECUCAO.md` antes de codificar
- Testes/evidências: —

### CHG-006 — Especificação da Etapa 02 (quiz)
- Data: 2026-12-25
- Origem: autorização CHG-005
- Motivo: registrar a especificação antes de codificar (MASTER §5)
- Documentos afetados: 06 (§9)
- Decisão: aguardando aprovação; 7 pendências listadas em 06 §9.6
- Aprovado por: —
- Implementação: —
- Testes/evidências: —

### CHG-007 — Primeiro admin e correções de sessão/auditoria em desenvolvimento
- Data: 2026-12-25
- Origem: autorização do responsável para criar o primeiro admin e ajustar cookies em dev
- Motivo: nenhum usuário existia; três defeitos impediam o acesso
- Documentos afetados: 06 (§8.4), COMANDOS
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação:
  - nomes de cookie configuráveis (`COOKIE_APP`, `COOKIE_PAINEL`); padrão `__Host-VivaApp`/`__Host-VivaPainel`; `.env` de dev usa `VivaApp`/`VivaPainel` (HTTP sem `Secure`). O resolver passou a ler e escrever o cookie pelo mesmo nome configurado (antes lia um nome fixo);
  - `AuditoriaService`: evento gravado após o término da transação externa, em transação própria (antes travava por chave estrangeira com `Lock wait timeout` ao criar usuário);
  - `SessaoService.salvarAutenticacao`: contexto do Spring Security salvo na sessão (antes toda rota protegida respondia 403 após o login);
  - `.env`: `DB_URL` com o banco `vivaleve`, `VIVALEVE_CRYPTO_KEY` fixa de desenvolvimento, `VIVALEVE_BOOTSTRAP_TOKEN_HASH`;
  - bootstrap executado: `admin@vivaleve.local`, papel `admin`, estado `ativa`.
- Testes/evidências: `mvnw clean package` 18/18; bootstrap `201`; login `200`; `/painel/auth/me` `200` com `fator2Concluido=false`; rota de admin antes do 2FA `403`; início do 2FA `200`; auditoria com `USUARIO_EQUIPE_CRIADO`, `BOOTSTRAP_EXECUTADO`, `LOGIN_SUCESSO`.
- Pendente: segunda chamada ao bootstrap responde `400` em vez de `409`, e login com e-mail inexistente responde `400` em vez de `401` — ambos pela regra de auditoria que exige ator ou sujeito (decisão pendente).

### CHG-008 — 2FA do painel desativado temporariamente em desenvolvimento
- Data: 2026-12-25
- Origem: decisão do responsável ("no momento desative essa função mas registre como pendente")
- Motivo: liberar o uso do painel em desenvolvimento antes de a tela de 2FA ter QR code
- Documentos afetados: 04 (§6, exceção temporária), 06 (§8.4), COMANDOS
- Decisão: aprovada como **exceção temporária de desenvolvimento**; o requisito de 2FA para a equipe (04 §6) continua válido
- Aprovado por: responsável pelo produto
- Implementação: propriedade `vivaleve.seguranca.exigir-2fa-painel` (`VIVALEVE_EXIGIR_2FA_PAINEL`), padrão `true`; o `.env` de desenvolvimento define `false`. A API **recusa iniciar** com `false` nos perfis `prod` e `hml` e registra aviso no log ao iniciar. Ajuste em `SegurancaConfig`: `/painel/auth/me`, `/painel/auth/logout` e `/painel/2fa/**` também aceitam sessão completa (antes davam 403 inclusive após concluir o 2FA).
- Testes/evidências: `mvnw clean package` 18/18; login `200`; `/painel/auth/me` `200` com `fator2Concluido=true`; logout `204`; `/me` após logout `403`; aviso `2FA DO PAINEL DESATIVADO` no log.
- **PENDENTE (bloqueia homologação/produção):** reativar o 2FA (remover `VIVALEVE_EXIGIR_2FA_PAINEL=false`), exibir QR code na configuração em vez do segredo em texto, refazer a configuração do admin com segredo novo (o segredo atual foi exposto em captura de tela) e testar o fluxo completo no navegador.

### CHG-009 — Quiz público implementado (Etapa 02, parte 1)
- Data: 2026-12-25
- Origem: decisão do responsável ("ative o quiz") e respostas às pendências 9.6-1, 9.6-3, 9.6-5 e 9.6-6
- Motivo: abrir a porta de entrada do produto
- Documentos afetados: 06 (§9.11, §9.12), CHG-006 (especificação passa a aprovada)
- Decisão: aprovada — só maiores de 18; perguntas de corpo só com texto; retenção de 7 dias para todos; anti-robô só por limite de requisições
- Aprovado por: responsável pelo produto
- Implementação: `V3__quiz_publico.sql`, `com.vivaleve.quiz.QuizService`/`QuizController`, `TaxaLimiteService.permitir`, ajuste em `ConsentimentoService` (sujeito anônimo sem auditoria), `apps/app/src/Quiz.tsx`, rota `/` = quiz e `/entrar` = login
- Testes/evidências: ver 06 §9.12
- Pendente: prévia (9.6-2), triagem clínica (9.6-4), validação jurídica do texto de consentimento (9.6-7)

### CHG-010 — Vitrine de oferta após o quiz (sem pagamento)
- Data: 2026-12-25
- Origem: decisão do responsável ("implantar as imagens 48 a 52 em sequência"; escolha "Oferta sem pagamento" e preços)
- Motivo: mostrar planos e condições logo após a compilação do quiz
- Documentos afetados: MASTER §5 (autorização parcial da etapa comercial), 05, 06 §9
- Decisão: aprovada **somente a vitrine**: planos, preços, benefícios, direito de arrependimento e perguntas frequentes. Checkout, Asaas, cobrança e criação de conta continuam **não autorizados**. Planos: Mensal R$ 39,90 (1 mês), Trimestral R$ 99,90 (3 meses, destaque "Recomendado"), Anual R$ 299,90 (12 meses); sem teste gratuito; renovação automática pelo mesmo valor
- Aprovado por: responsável pelo produto
- Implementação: `V4__oferta_planos.sql` (`plano_comercial`, versionado, valores em centavos); `com.vivaleve.comercial.OfertaController` (`GET /app/oferta/planos`, público; valores por mês e por dia calculados no backend); `apps/app/src/Oferta.tsx` exibida após a tela "Compilando". Botão "Assinar" apenas informa "As assinaturas abrem em breve. Nenhum valor foi cobrado."
- Elementos das telas 48–52 **não reproduzidos** (06 §9.1): cronômetro de oferta, preço "de/por", teste de 1 semana, fotos de antes/depois, depoimentos, estatísticas, logotipos de meios de pagamento, garantia de 30 dias e marca de terceiro
- Testes/evidências: `mvnw clean package` 24/24; V4 aplicada; `GET /app/oferta/planos` → 200 com os 3 planos (R$ 1,33 / 1,11 / 0,83 por dia); `tsc` do app sem erros
- Pendente: etapa comercial completa (checkout, Asaas, webhook, conta); validação jurídica dos textos de renovação e arrependimento; aprovação comercial final dos preços

### CHG-011 — Paleta Vivaleve aplicada ao quiz e à oferta
- Data: 2026-12-25
- Origem: análise das cores de `img/` aprovada pelo responsável
- Motivo: o quiz e a oferta usavam o verde padrão do Tailwind (`#10B981`), fora da identidade das telas de referência
- Documentos afetados: 06 §9
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: tokens em `apps/app/src/index.css` (`@theme`): primaria `#C3E66E`, primaria-suave `#DFF9A2`, secundaria `#FFCB65`, secundaria-suave `#FFE6B5`, destaque `#FFA157`, destaque-suave `#FFE1C9`, fundo `#F9F4F1`, superficie `#FFFFFF`, trilha `#F6F6F8`, texto `#252831`, texto-2 `#50535A`, texto-3 `#888B90`; fonte Poppins; raios 20/12/8 px. Regras: verde só em ação principal e sempre com texto escuro (branco sobre verde = 1,4:1); laranja para progresso e plano recomendado; laranja/amarelo nunca como texto sobre fundo claro; descrições em texto-2 (7,7:1). `Quiz.tsx` e `Oferta.tsx` migrados para os tokens
- Observação: as telas de `img/` são do kit "Nutrigo" (© Peterdraw); usadas só como referência de paleta e organização, sem copiar ilustrações, fotos ou layouts
- Testes/evidências: `tsc` e `vite build` sem erros; classes dos tokens presentes no CSS gerado

### CHG-012 — Ajustes de tom emocional e funil anônimo do quiz
- Data: 2026-12-25
- Origem: pesquisa sobre cores e emoções aprovada pelo responsável ("ajuste")
- Motivo: reduzir estímulo em momentos sensíveis (peso, hábitos difíceis) e medir onde as pessoas desistem
- Documentos afetados: 06 §9
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: (1) IMC exibido na tela do peso desejado com texto neutro de acolhimento, sem classificação; (2) barra de progresso em amarelo (`secundaria`) no consentimento e nas perguntas de saúde, laranja no restante; (3) oferta sem o selo "−X kg": mostra "Hoje → Sua meta"; (4) contadores agregados em `quiz_contador` (`quiz_iniciado`, `etapa:<pergunta>` uma vez por sessão, `consentimento_saude:aceito/recusado`, `encerrado_menor_idade`, `quiz_concluido`, `oferta:oferta_vista`, `oferta:assinar_clicado`) — sem sessão, IP ou resposta; `POST /app/oferta/eventos` (lista fechada, limite por IP); `GET /painel/quiz/funil` (equipe autenticada)
- Testes/evidências: `mvnw clean package` 24/24; resposta alterada conta uma vez; evento inválido `400`; funil sem login `403` e com admin `200`; `tsc` do app sem erros
- Observação: contagem começa nesta versão; sessões anteriores não estão no funil

### CHG-013 — Pagamento pelo Asaas (checkout, confirmação e criação de conta)
- Data: 2026-12-25
- Origem: decisão do responsável ("implante o pagamento")
- Motivo: permitir a contratação dos planos exibidos na oferta (CHG-010)
- Documentos afetados: MASTER §5 (etapa comercial autorizada), 05, 06
- Decisão: aprovada para o **sandbox** do Asaas; produção exige nova autorização, chave de produção e os pré-requisitos jurídicos
- Aprovado por: responsável pelo produto
- Implementação:
  - `V5__checkout_asaas.sql`: `assinatura` (nome, e-mail e CPF cifrados; preço e versão do plano gravados), `pagamento` (estado interno + `status_provedor`), `pagamento_evento` (webhook gravado antes de processar, evento repetido ignorado), `historico_assinatura`;
  - `AsaasCliente` (adaptador): cliente, assinatura com `billingType=UNDEFINED` (a pessoa escolhe Pix, boleto ou cartão na página do Asaas; o Vivaleve não recebe dados de cartão), primeira cobrança e consulta;
  - `CheckoutService`: preço sempre de `plano_comercial`; CPF validado; e-mail com assinatura ativa é recusado; status do Asaas convertido para estados internos; sem regressão (confirmado não volta a pendente); confirmação cria a conta do membro (idempotente) e ativa a assinatura;
  - consulta ativa: `GET /app/checkout/status` consulta o Asaas no máximo a cada 5 s enquanto o pagamento está pendente (não depende do webhook);
  - `POST /webhooks/asaas`: exige `asaas-access-token` igual a `ASAAS_WEBHOOK_TOKEN` (vazio = recusa tudo), fora de CSRF;
  - app: `Checkout.tsx` (nome, e-mail, CPF → página do Asaas em nova aba → acompanhamento), `Ativar.tsx` (`/ativar?token=`);
  - dev sem SMTP: `VIVALEVE_EXIBIR_LINK_ATIVACAO=true` mostra o link de criação de senha após a confirmação (token só em memória); proibido em `prod`/`hml` (a API não inicia).
- Testes/evidências: `mvnw clean package` 27/27 (CPF, mapeamento de status, ciclos); CPF inválido `400`; plano inexistente `400`; falha do provedor `503 PAGAMENTO_INDISPONIVEL`; webhook sem token `401`; CPF não aparece em claro no banco nem no log; `tsc` do app sem erros.
- **Bloqueado:** a chave `ASAAS_API_KEY` do `.env` é recusada pelo sandbox (`invalid_access_token`); o fluxo completo (cobrança, pagamento simulado, confirmação, conta) não foi testado.
- Pendente: webhook precisa de URL pública (em dev só a consulta ativa funciona); cancelamento, reembolso de 7 dias, renovação, atraso e estorno/chargeback (só registrados, sem efeito no acesso); e-mail transacional (SMTP); validação jurídica de termos e política de reembolso.

### CHG-014 — 2FA do painel com QR code e reativado
- Data: 2026-12-25
- Origem: decisão do responsável ("implante 2FA com QR code"); encerra a exceção temporária do CHG-008
- Documentos afetados: 04 (§6), 06 §8.4, COMANDOS §13
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: `apps/painel/src/QrCode2fa.tsx` gera o QR code no navegador a partir da URI `otpauth://` (biblioteca `qrcode@1.5.4`, sem serviço externo), com instruções em 3 passos; a chave em texto fica oculta atrás de "Não consegue ler o código? Mostrar a chave". `VIVALEVE_EXIGIR_2FA_PAINEL=false` removido do `.env`: o 2FA volta a ser obrigatório para `admin` e `nutricionista`
- Testes/evidências: login `200` com `fator2Concluido=false`; rota de admin antes do 2FA `403`; iniciar gera segredo novo (diferente dos expostos em capturas); confirmação com código TOTP calculado `200` e 8 códigos de recuperação; rota de admin depois `200`; mesmo código reutilizado em novo login `400` (anti-replay); `tsc` e `vitest` do painel sem erros
- Observação: o teste ativou o 2FA do admin com um segredo de teste; a configuração foi apagada em seguida (`usuario_totp`, `codigo_recuperacao_2fa`) e as sessões encerradas, para o responsável configurar no próprio celular
- Pendente da CHG-008 resolvido; continua pendente: teste no navegador pelo responsável

### CHG-015 — Pagamento simulado em desenvolvimento e renovação automática do token CSRF
- Data: 2026-12-25
- Origem: decisão do responsável ("deve liberar para entrar no sistema") com a chave sandbox do Asaas inválida
- Motivo: permitir testar a compra completa até o login do assinante sem chave válida do Asaas; corrigir "Falha na requisição" após sessão expirada
- Documentos afetados: 05 §8, COMANDOS
- Decisão: aprovada como recurso **somente de desenvolvimento**
- Aprovado por: responsável pelo produto
- Implementação: `VIVALEVE_PAGAMENTO_SIMULADO=true` no `.env` de dev faz o `AsaasCliente` gerar identificadores fictícios (`sim_*`) sem chamar o Asaas; `POST /app/checkout/simular-confirmacao` confirma a cobrança pelo mesmo caminho idempotente do webhook (404 fora do modo simulado); botão "Simular pagamento confirmado" na tela de espera, com aviso de que nenhuma cobrança real foi criada; a API não inicia com o modo simulado em `prod`/`hml` e registra aviso no log. Clientes HTTP do app e do painel renovam o token CSRF e repetem o pedido uma vez ao receber 403 sem código
- Testes/evidências: `mvnw clean package` 27/27; checkout `201` (`simulado=true`); simulação → assinatura `ativa`, pagamento `confirmado`, conta criada; consulta seguinte não regride; criação de senha `204`; login do assinante `200` com papel `membro`; segunda assinatura com o mesmo e-mail `409 JA_ASSINANTE`; `tsc`/`vitest` dos dois apps sem erros
- Pendente: trocar por chave sandbox válida (`VIVALEVE_PAGAMENTO_SIMULADO=false`) para testar o Asaas real

### CHG-016 — Estrutura da área do assinante
- Data: 2026-12-25
- Origem: responsável ("não entra no sistema": após o login só aparecia o id da sessão)
- Documentos afetados: 06
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: `GET /app/me/resumo` (nome do perfil e assinatura do próprio usuário da sessão: plano, valor, estado, próxima cobrança calculada, prazo de arrependimento de 7 dias); `apps/app/src/AreaAssinante.tsx` com menu lateral (desktop) e menu hambúrguer (celular), saudação, cartão "Seu plano alimentar — em preparação", cartões das funções futuras marcados "em breve" e aba Assinatura; `/entrar` abre direto a área quando já há sessão
- Testes/evidências: `mvnw clean package` 27/27; login do assinante `200`; resumo `200` com plano Trimestral, próxima cobrança 25/03/2027 e arrependimento até 01/01/2027; resumo sem login `403`; `tsc` do app sem erros
- Pendente (fase B): plano alimentar, receitas, lista de compras, diário e progresso; cancelamento e reembolso pelo aplicativo

### CHG-017 — Especificação da Etapa 03 (motor nutricional e plano alimentar)
- Data: 2026-12-25
- Origem: responsável ("continue")
- Motivo: registrar a especificação da entrega nutricional antes de codificar
- Documentos afetados: 06 (§10)
- Decisão: aguardando aprovação e autorização no MASTER; regras clínicas registradas como proposta (origem PLANO_DEV v1.3), pendentes de validação por nutricionista
- Aprovado por: —
- Implementação: —
- Testes/evidências: —

### CHG-018 — Retenção: apagar só de quem não assinar (Etapa 03A)
- Data: 2026-12-25
- Origem: decisão do responsável ("deve apagar se não assinar")
- Motivo: as respostas do quiz de quem assina eram apagadas em 7 dias, e o motor nutricional depende delas
- Documentos afetados: MASTER §5 (Etapa 03A autorizada), 06 §9.11 e §10.2
- Decisão: aprovada. Quem **não** assina: quiz apagado em 7 dias (sem mudança). Quem assina: respostas transferidas para a conta
- Aprovado por: responsável pelo produto
- Implementação: `V6__perfil_nutricional.sql` (respostas cifradas por usuário, versão do quiz, origem); checkout liga a assinatura à sessão do quiz concluída no mesmo navegador (`assinatura.quiz_sessao_public_id`) e prorroga a retenção dessa sessão por mais 7 dias enquanto o pagamento está pendente; na confirmação, as respostas vão para `perfil_nutricional` (AES-256-GCM, AAD por usuário), o consentimento de saúde anônimo é vinculado à conta (`consentimento_vinculo`) e só então a sessão anônima é apagada
- Testes/evidências: `mvnw clean package` 27/27; quiz completo → checkout `201` com sessão ligada e retenção prorrogada (~165 h); pagamento confirmado → `perfil_nutricional` com 844 bytes cifrados, sessão do quiz apagada, consentimento vinculado; sessões de quem não assinou continuam sob a retenção de 7 dias
- Pendente: edição do perfil pelo assinante; assinante que pagou sem ter feito o quiz no mesmo navegador fica sem perfil (precisará refazer as perguntas na área do assinante)

### CHG-019 — Base TACO importada e geração automática por otimização (Etapa 03B, parte 1)
- Data: 2026-12-25
- Origem: decisão do responsável ("sim. importe a tabela taco"; aprovação da abordagem de geração automática)
- Documentos afetados: MASTER §5, 03, 06 §10.2 e §10.7, COMANDOS
- Decisão: aprovada a importação da TACO e a abordagem de montagem determinística por otimização (sem IA generativa)
- Aprovado por: responsável pelo produto
- Fonte: TACO 4ª edição revisada e ampliada, NEPA/UNICAMP, 2011 — planilha oficial em https://www.nepa.unicamp.br/arquivo/uploads/taco-4a-edicao/taco-4a-edicao-2/ (SHA-256 `a66b8ec528daeabc63bc2b015fc9bd8c6d76b941c2fc0ed93a4311d449302d14`). Termos na página de créditos do PDF oficial: "É permitida a reprodução total ou parcial do material, desde que seja citada a fonte." Citação gravada em `fonte_nutricional`
- Implementação: `tools/taco/gerar_seed_taco.py` gera `V7__base_taco_4ed.sql` (não editar à mão): `fonte_nutricional`, `grupo_alimento` (15), `alimento` (597; 26 nutrientes por 100 g; `qualificadores` JSON; `macros_completos`). Códigos: `Tr` → 0 "traco"; `NA` → 0 "nao_aplicavel"; `*` → NULL "reavaliacao"; vazio → NULL "nao_analisado"; malformado → NULL "invalido_na_fonte"
- Testes/evidências: V7 aplicada; 597 alimentos, 572 com macros completos, 25 incompletos (fora do plano automático); conferência por amostragem com valores publicados (arroz tipo 1 cozido 128 kcal; peito de frango cru 119 kcal/21,5 g; feijão carioca cozido 76 kcal/8,5 g de fibra)
- Achados na fonte: (1) alimento 373 (carne bovina, paleta, com gordura, crua), piridoxina `,0,02` malformado na planilha oficial → NULL; (2) 42 alimentos com energia declarada >15% diferente de 4P+9L+4C, quase todos hortaliças: esperado (carboidrato da TACO inclui fibra; fatores próprios). A TACO não informa açúcar livre: a trava de açúcar (10.6) precisará de outra fonte ou de marcação nas receitas
- Pendente: alérgenos por alimento (marcação pelo nutricionista), medidas caseiras, cadastro de receitas

### CHG-020 — Área do assinante: layout e cartão "Seus dados"
- Data: 2026-12-25
- Origem: responsável (captura da área do assinante)
- Documentos afetados: 06
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: menu sem quebra de linha (etiqueta "em breve" compacta, menu com 288 px); conteúdo limitado a ~1.024 px de largura e centralizado; `GET /app/me/resumo` passa a devolver o perfil decifrado do próprio usuário (altura, peso, meta, IMC calculado e preferências com os textos das opções do quiz); cartão "Seus dados" na área do assinante. Metas de calorias e água **não** são exibidas (dependem de validação clínica)
- Testes/evidências: `mvnw clean package` 27/27; fluxo novo quiz → checkout → simulação → senha → login; resumo com altura 168 cm, peso 78,5 kg, meta 70 kg, IMC 27,8 e preferências; `tsc` do app sem erros
- Observação: contas criadas antes da CHG-018 (ou sem quiz no mesmo navegador) não têm perfil e não mostram o cartão

### CHG-021 — Plano alimentar automático em modo de teste (Etapas 03B, 03C e 03D)
- Data: 2026-12-25
- Origem: decisão do responsável ("sim" — usar as regras clínicas propostas e receitas iniciais em ambiente de teste, antes da validação do nutricionista)
- Documentos afetados: MASTER §5, 06 §10
- Decisão: aprovada **somente em modo de teste**. Em `prod`/`hml` o plano não é gerado enquanto `vivaleve.plano.regras-validadas=false` (503 "estará disponível após a validação"). Todas as telas do plano mostram "Versão de teste: regras e receitas pendentes de validação por nutricionista."
- Aprovado por: responsável pelo produto
- Implementação:
  - `V8__receitas_plano.sql`: 40 receitas em rascunho (16 de café/lanche, 24 de almoço/jantar), 133 ingredientes da TACO com medida caseira, alérgenos de 21 alimentos (glúten, lactose, ovos, castanhas, peixe), `plano_alimentar` com snapshot cifrado;
  - `MotorMetas`: Mifflin-St Jeor × fator de atividade; déficit = menor entre 20% do gasto e 1% do peso/semana; piso 1.200/1.500 kcal e ≥ TMB; IMC < 18,5 sem déficit; ganho +10%; proteína 1,6 g/kg (2,0 no ganho), gordura ≥ 25% e ≥ 0,6 g/kg, carboidrato ≥ 130 g ou encaminha;
  - `GeradorPlano`: 7 dias; distribuição por 2–5 refeições; alergia = exclusão absoluta (frutos do mar exclui também peixe); dieta vegetariana/vegana/pescetariana nunca relaxada; tempo e habilidade relaxados com aviso se houver menos de 3 opções; porção 0,5×–2× em passos de 0,25; no máximo 2 usos por receita na semana e nunca na mesma refeição em dias seguidos; busca local determinística minimizando desvio de kcal, macros, excesso de sódio e falta de fibra;
  - `ValidadorPlano` (independente): alérgeno restrito ou metas inviáveis bloqueiam (estado `revisao_necessaria`, plano não exibido); kcal fora de ±10%, proteína < 1,2 g/kg, fibra < 25 g e sódio > 2.000 mg viram alertas;
  - nutrição das receitas sempre calculada dos ingredientes da TACO; receita com ingrediente incompleto não entra; snapshot guarda metas, refeições, nutrientes, ingredientes e modo de preparo do momento;
  - API: `GET /app/plano` (gera o primeiro se não houver), `POST /app/plano/gerar`, `GET /app/plano/compras`; app: abas Plano alimentar (dias, metas × realizado, refeições com ingredientes e preparo), Receitas e Lista de compras.
- Testes/evidências: `mvnw clean package` 35/35 (8 do motor: metas de referência 1.484/2.041/1.630 kcal, piso, IMC baixo, ganho, alergia, repetição, determinismo, falta de opções, validador, dieta vegana); usuário de teste (92 kg, meta 82 kg, moderado, 5 refeições): metas 2.300 kcal / P 147 g / G 64 g / C 284 g; 7 dias entre 2.285 e 2.304 kcal, sódio 712–1.480 mg, fibra 34–65 g, nenhum alerta; plano anterior preservado como `substituido`; plano sem login `403`; `tsc` do app sem erros
- Pendente: validação clínica das regras e das 40 receitas por nutricionista; perguntas de triagem; troca de refeição pelo assinante; diário e progresso (03F); fila de revisão no painel (03E); geração em segundo plano na confirmação do pagamento

### CHG-022 — Diário alimentar, progresso e troca de refeição (Etapa 03F)
- Data: 2026-12-25
- Origem: decisão do responsável ("1 e 2")
- Documentos afetados: 06 §10.2
- Decisão: aprovada (modo de teste, como o plano)
- Aprovado por: responsável pelo produto
- Implementação:
  - `V9__diario_progresso.sql`: `registro_saude` (refeição, água, sono, passos, corpo) com conteúdo **cifrado** por registro; só dono, tipo e data em claro;
  - diário (`GET /app/diario`, `POST /app/diario/refeicoes`, `DELETE /app/diario/registros/{id}`, `PUT /app/diario/metricas`): refeição do plano do dia com um clique ou alimento da TACO × gramas (1–2.000 g, só alimentos completos); nutrição calculada no servidor e congelada; sentimento opcional sem opção de culpa (satisfeito, ainda com fome, cheio demais, bem-disposto); dia do plano = ciclo de 7 dias a partir de `inicio` do plano; datas entre hoje e 1 ano atrás;
  - busca de alimentos `GET /app/alimentos?q=` (TACO, só completos, 20 resultados);
  - progresso (`GET/POST /app/progresso`): peso 30–300 kg, cintura e quadril 40–250 cm, IMC calculado; gráfico SVG com linha da meta; linguagem neutra;
  - troca de refeição (`GET /app/plano/alternativas`, `POST /app/plano/trocar`): até 3 alternativas compatíveis (alergias, dieta, no máximo 2 usos/semana, não repetir no dia nem na mesma refeição em dias vizinhos), porção ajustada às calorias da refeição trocada; recusa receita fora da lista; nova versão do plano, anterior preservada como `substituido`, histórico em `trocas`; alertas do dia recalculados;
  - app: abas Diário alimentar e Progresso; botão "Trocar esta refeição" nos cartões do plano; nenhum item do menu fica "em breve".
- Testes/evidências: `mvnw clean package` 35/35; alternativas para o almoço com 784–808 kcal (refeição original ~800); troca aplicada e dia mantido em 2.300 kcal; troca inválida `400`; registro do café do plano com sentimento; busca "banana"; registro de 120 g de banana; 5.000 g e sentimento "culpa" recusados (`400`); métricas salvas; peso 91,2 kg com IMC 28,8; peso 10 kg recusado; exclusão por outro usuário `404`; sem login `403`; nenhum registro em claro no banco; `tsc` e `vite build` do app sem erros
- Pendente: alerta clínico de perda > 1,5%/semana (regra proposta, depende de validação); fotos de progresso; troca de refeição registrada também na revisão do nutricionista

### CHG-023 — Painel do assinante no layout de 3 colunas
- Data: 2026-12-25
- Origem: responsável ("siga esse layout com suas cores" — captura do painel do kit Nutrigo/Peterdraw)
- Documentos afetados: —
- Decisão: aprovada; o kit é referência de **organização** apenas (sem ilustrações, fotos, textos ou marca)
- Aprovado por: responsável pelo produto
- Implementação: `apps/app/src/Painel.tsx` na aba "Painel": saudação; cartões de peso, passos, sono e água (meta de água 35 ml/kg, regra proposta); medidor em arco do peso inicial até a meta; anel de calorias restantes com carboidratos, proteínas e gorduras consumidos × meta; refeições de hoje do plano; coluna direita com calendário da semana (dias futuros desabilitados), refeições do dia selecionado com caixa de marcar que registra no diário, e atividade do dia. Ícones de traço próprios em SVG. "Seus dados" e a assinatura foram para a aba "Minha conta". Fora (não existem no MVP ou seriam inventados): exercícios, calorias queimadas, mensagens, notificações, cartão de promoção
- Testes/evidências: `tsc` e `vite build` do app sem erros; dados vindos de `/app/diario` e `/app/progresso` (testados no CHG-022)

### CHG-024 — Página de Progresso no layout de referência
- Data: 2026-12-25
- Origem: responsável (captura da página de progresso do kit Nutrigo/Peterdraw, como referência de organização)
- Documentos afetados: —
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: registro corporal ganha tórax (50–200 cm), braço (15–80 cm) e coxa (25–120 cm), além de cintura e quadril; `GET /app/progresso` devolve os últimos 7 dias (calorias registradas, água, sono), a meta de calorias do plano e a meta de água (35 ml/kg, regra proposta); `Progresso.tsx` com silhueta própria em SVG marcando as 5 medidas mais recentes, acompanhamento do peso (inicial, atual, meta e curva), tabela das últimas 6 medições, e coluna com barras de calorias consumidas × meta, horas de sono e hidratação × meta. Formulário de registro abre por botão. Fora: fotos de progresso (dependem de armazenamento seguro com remoção de EXIF), calorias queimadas e fases do sono (não medidos)
- Testes/evidências: `mvnw clean package` 35/35; registro com as 5 medidas; histórico de 7 dias com 1.451 kcal, 1,5 L e 7,5 h no dia atual; meta de 2.300 kcal e 3,2 L; braço de 5 cm recusado; `tsc` do app sem erros

### CHG-025 — Plano alimentar de 3 meses exibido por semana, com próximo plano; troca equilibra macronutrientes
- Data: 2026-12-25
- Origem: responsável ("o plano alimentar deve ser elaborado para 3 meses, mas deve ir aparecendo para 7 dias; deve indicar o próximo plano alimentar")
- Documentos afetados: 06 §10.7
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação:
  - geração de **12 semanas** de uma vez (84 dias), semente diferente por semana e penalidade para receitas da semana anterior (variedade); cada semana validada separadamente; snapshot único e cifrado (~300 KB);
  - `GET /app/plano?semana=N` (padrão: semana corrente pela data); resposta traz datas dos dias, semana exibida e corrente, início e fim da semana, fim do plano e `proxima` (semana, início, fim); compras, alternativas e troca recebem a semana; diário localiza semana e dia pela data; planos antigos de uma semana são refeitos automaticamente;
  - **correção:** alternativas de troca agora são escolhidas pela nota do dia inteiro depois da troca (calorias e macronutrientes), com a porção que minimiza essa nota — antes só as calorias contavam e a troca podia derrubar a proteína (ex.: 105 g para meta de 147 g);
  - app: navegação "‹ Semana N de 12 ›" com período e data final do plano, selo "esta semana", dias com dia da semana e data ("Hoje"), cartão "Próximo plano alimentar — Semana N+1: dd/mm a dd/mm" com botão para ver, aviso na última semana; receitas e compras por semana.
- Testes/evidências: `mvnw clean package` 35/35; 12 semanas de 25/12/2026 a 18/03/2027; semanas 1, 2, 3 e 12 com 23–24 receitas distintas, kcal entre 2.243 e 2.319 (meta 2.300) e nenhum alerta; semana 13 pedida → 12 sem próximo; troca do almoço: dia de P 148/G 65 para P 147/G 63 (metas 147/64); compras da semana 2 (01/01 a 07/01/2027); diário de hoje = semana 1, dia 1; `tsc` e `vite build` sem erros
- Pendente: recalcular as semanas futuras quando o peso registrado mudar significativamente (regra clínica a validar); geração de novo ciclo ao fim dos 3 meses

### CHG-026 — Verificação de todos os botões de salvar, alterar e remover
- Data: 2026-12-25
- Origem: responsável ("todos os botões de salvar, remover, alterar devem estar funcionando")
- Documentos afetados: —
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: inventário de 54 botões/formulários em 12 telas e 40 chamadas da API; acrescentado **Remover medição** no Progresso (`DELETE /app/progresso/{data}`, com confirmação); água, sono e passos passam a ser **apagados** quando o campo é salvo vazio (antes o valor antigo permanecia); teste automatizado de ponta a ponta (`scratchpad/testar_botoes.py`) pelo mesmo caminho da tela (HTTPS, proxy do Vite, cookies, CSRF e repetição após token vencido)
- Testes/evidências: 37 de 37 verificações OK — quiz (iniciar, responder 29 perguntas, alterar resposta, pular opcional, aceitar/recusar consentimento, concluir, recomeçar), oferta, checkout, simulação, criar senha, entrar, plano (abrir 12 semanas, navegar, alternativas, trocar, troca inválida 400, gerar novo), compras, diário (registrar do plano com sentimento, buscar, registrar alimento, salvar/alterar/apagar métricas, remover, dia anterior), progresso (salvar, alterar, remover, remover inexistente 404), sair; painel (entrar, configurar e validar 2FA, sair). `mvnw` 35/35; `tsc` dos dois apps sem erros. O 2FA do admin ativado pelo teste foi apagado em seguida
- Não existe ainda (não é defeito de botão): editar um registro do diário (hoje é remover e registrar de novo), editar os dados do perfil, cancelar assinatura e pedir reembolso pelo app

### CHG-027 — Editar perfil, editar diário, cancelar assinatura, reembolso e bloqueio de acesso
- Data: 2026-12-25
- Origem: responsável ("sim" — implementar as três funções que faltavam)
- Documentos afetados: 05 (cancelamento e reembolso)
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação:
  - **Editar perfil** (`GET/PUT /app/me/perfil`): nome, peso, meta, altura, atividade, refeições por dia, tipo de alimentação, restrições, tempo para cozinhar e habilidade; validação com as mesmas regras do quiz (`QuizService.validarResposta`); campos fora da lista recusados; mudança em campo que afeta o plano **refaz as 12 semanas** na hora; perfil marcado com origem `assinante`;
  - **Editar registro do diário** (`PUT /app/diario/registros/{id}`): refeição e sentimento sempre; quantidade só em alimento avulso (nutrição recalculada pela TACO); novos registros de alimento guardam código e gramas;
  - **Cancelar** (`POST /app/assinatura/cancelar`): recorrência encerrada no Asaas; estado `cancelada`, `acesso_ate` = fim do período pago;
  - **Reembolso** (`POST /app/assinatura/reembolso`): só até 7 dias após o 1º pagamento e uma única vez; estorno no Asaas (Pix/cartão) ou devolução por Pix com chave cifrada (boleto, fica `em_processamento` para a operação); acesso encerrado na solicitação; falha do provedor registrada como `falhou`;
  - **Bloqueio de acesso** (`AcessoAssinaturaFilter`): plano, diário, progresso, alimentos e perfil exigem assinatura ativa ou cancelada dentro do período pago; reembolsada recebe `403 ASSINATURA_INATIVA`, mas continua vendo Minha conta;
  - `V10__cancelamento_reembolso.sql` (estado `reembolsada`, `cancelada_em`, `acesso_ate`, motivo; tabela `reembolso`);
  - app: tela **Minha conta** (formulário do perfil com aviso de plano refeito; cartão da assinatura com "Desistir e receber reembolso" até a data limite e "Cancelar assinatura", confirmação explicando as consequências, motivo opcional, chave Pix para boleto); Diário com **Editar** e confirmação ao **Remover**;
  - correção: nome do perfil gravado imediatamente (`saveAndFlush`), antes a resposta mostrava o nome anterior.
- Testes/evidências: 22/22 verificações novas (perfil, plano refeito sem glúten/lactose e com 3 refeições, kcal 2.040 → 2.010, recusas de peso fora da faixa, "Nenhuma" combinada e campo não editável; diário 105 → 210 kcal ao dobrar a quantidade, limpar sentimento, recusa em refeição do plano, outro usuário 404; cancelamento com acesso até 24/03/2027, recusas de repetição; reembolso concluído, acesso ao plano e diário 403, Minha conta 200, segundo reembolso 409) e regressão 37/37; `mvnw` 35/35; `tsc` e `vite build` sem erros. Observação: o limite antirrobô do quiz (200 respostas/15 min por IP) disparou durante os testes em série, como esperado
- Pendente: fila do admin para reembolsos por boleto e falhas; e-mail de confirmação do cancelamento/reembolso (depende de SMTP); validação jurídica dos textos

### CHG-028 — Correção das páginas em branco, layout de aplicativo no celular e fontes menores
- Data: 2026-12-25
- Origem: responsável (captura da página Plano alimentar em branco; "no celular deve ter o layout de um aplicativo"; "fontes um pouco grandes")
- Documentos afetados: —
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação:
  - **correção:** ao incluir "Minha conta" (CHG-027), a edição removeu as linhas que exibiam Plano, Receitas, Compras, Diário e Progresso; essas abas ficavam em branco. Restauradas. Os testes da época eram só de API e não detectaram;
  - celular (< 768 px): cabeçalho fixo compacto com o título da página e "Sair"; **barra de abas fixa embaixo** (Painel, Plano, Diário, Progresso, Conta) com ícones próprios e área segura do iPhone; Receitas e Compras como abas internas do Plano (Cardápio | Receitas | Compras); menu ☰ removido; saudação do Painel só no cabeçalho; cartões do Painel em 2 colunas e mais compactos;
  - computador: menu lateral mantido (256 px) e título da página no topo;
  - fontes: tamanho base 14 px no celular e 15 px a partir de tablet (antes 16 px); como o layout usa rem, textos, espaçamentos e botões acompanham.
- Testes/evidências: `tsc` e `vite build` sem erros. Teste em navegador real (Playwright + Edge) iniciado e interrompido pelo responsável; **pendente** repetir

### CHG-029 — Ícones indicativos em cartões, campos e ações
- Data: 2026-12-25
- Origem: responsável ("colocar ícones indicativos conforme os campos ou cards")
- Documentos afetados: —
- Decisão: aprovada
- Aprovado por: responsável pelo produto
- Implementação: `apps/app/src/Icones.tsx` com 37 ícones de traço próprios (24×24, cor do texto), `Pastilha` e `TituloCartao`; ícone por tipo de refeição (café, lanches, almoço, jantar). Aplicado em: menu lateral e barra inferior; títulos dos cartões do Painel, Plano, Receitas, Compras (ícone por grupo de alimento), Diário, Progresso e Minha conta; metas de calorias, proteína, carboidrato e gordura; campos de água, sono, passos e de todos os campos do perfil (peso, meta, altura, atividade, refeições, dieta, restrições, tempo, habilidade); ações Editar (lápis), Remover (lixeira), Trocar (setas), Registrar medidas (régua), Registrada (check), Próximo plano (calendário)
- Testes/evidências: `tsc` e `vite build` sem erros; conferência visual no navegador pendente

### CHG-030 — Ícones profissionais (Lucide) e visual mais discreto
- Data: 2026-12-25
- Origem: responsável ("os ícones estão pouco profissionais e chamativos")
- Documentos afetados: —
- Decisão: aprovada; substitui os desenhos próprios do CHG-029
- Aprovado por: responsável pelo produto
- Implementação: biblioteca `lucide-react@0.468.0` (MIT, mesma família do shadcn/ui), traço 1,75; `Icones.tsx` mapeia os mesmos nomes para os ícones da biblioteca (ex.: Scale, Flame, Egg, Wheat, Droplet, Coffee, Soup, ShoppingCart, NotebookPen, LineChart, Pencil, Trash2, ArrowLeftRight); pastilhas dos títulos em cinza-claro com ícone cinza (antes verde); ícones das metas 14 px; sem ícone antes do nome da receita (a etiqueta da refeição já indica); Painel, menu lateral, barra inferior e Sair passam a usar a biblioteca; desenhos próprios removidos
- Testes/evidências: `tsc` e `vite build` sem erros; conferência visual no navegador pendente

### CHG-031 — Ícones Phosphor duotone
- Data: 2026-12-25
- Origem: responsável ("importar do Flaticon"; depois "aplique o mais prático")
- Documentos afetados: —
- Decisão: aprovada. Flaticon descartado por exigir atribuição por autor (plano gratuito), proibir download automatizado e misturar estilos; adotada biblioteca livre com visual próximo
- Aprovado por: responsável pelo produto
- Implementação: `@phosphor-icons/react@2.1.7` (MIT, sem atribuição) em `Icones.tsx`, estilo duotone (traço com preenchimento suave) e ações (editar, remover, trocar, buscar, adicionar, confirmar, sair) em traço simples; ícones de alimentação próprios da biblioteca (tigela, ovo, grãos, fatia de laranja, café); `lucide-react` removido
- Testes/evidências: `tsc` e `vite build` sem erros; conferência visual no navegador pendente

### CHG-032 — Plano alimentar em grade semanal
- Data: 2026-12-25
- Arquivo: `apps/app/src/PlanoAlimentar.tsx`
- A visão "Cardápio" passou a ser uma grade com os dias nas linhas e as refeições nas colunas. Cada refeição tem um cabeçalho colorido, e cada célula é um cartão em tom suave, com ícone, nome da receita e kcal. Não há fotos de receitas, e o kit de referência é usado apenas como modelo de layout.
- Ao tocar numa célula, o dia é selecionado e o detalhe da receita (ingredientes, preparo e Trocar) abre abaixo, junto com as metas do dia. No celular, a grade rola na horizontal.
- Typecheck e build ok. Conferência visual pendente.

### CHG-033 — Quantidades explícitas nas refeições
- Data: 2026-12-25
- Arquivos: `nutricao/PlanoService.java` (itemMapa) e `apps/app/src/PlanoAlimentar.tsx`
- Cada ingrediente passa a ter `unidade` (`ml` para o grupo TACO "Bebidas", considerando 1 g ≈ 1 ml; `g` nos demais), e cada item recebe `totalG`.
- Na grade, cada célula mostra kcal e peso total. No detalhe, a quantidade em g ou ml aparece em destaque, a medida caseira vira apenas referência e um aviso orienta a respeitar as quantidades.
- Compilação do backend e typecheck ok. É preciso reiniciar a API.

### CHG-034 — Figura do corpo no Progresso
- Data: 2026-12-25
- A silhueta desenhada foi trocada pela imagem fornecida pelo cliente (`img_progresso.jpeg`, copiada para `apps/app/src/assets/corpo.jpeg`), com os marcadores das medidas sobrepostos em SVG. Build ok.

### CHG-035 — Diário: refeições do plano em cartões
- Data: 2026-12-25
- As refeições do plano no Diário viraram cartões em duas colunas, com ícone na cor da refeição, um contador e uma barra "X de Y feitas". O sentimento passou a ser escolhido em botões em pílula (antes era um select), e o botão "Comi esta refeição" ocupa a largura do cartão. Refeições registradas aparecem em verde, com um check.
- Teste no navegador: 16 verificações do desktop ok.

### CHG-036 — Lista de compras em checklist
- Data: 2026-12-25
- A lista agrupa os itens em cartões por grupo, em duas colunas no desktop. Cada item mostra o nome curto, o detalhe da TACO e a quantidade em uma etiqueta (bebidas em ml). Tocar num item marca como comprado. Um contador e uma barra mostram "X de Y no carrinho".
- As marcações ficam no localStorage do navegador, por semana. É uma conveniência pessoal e não vai para o servidor.
- Teste no navegador: 18 de 18 ok.

### CHG-037 — Nome curto preserva a forma do produto
- Data: 2026-12-25
- `nomeCurto` mantém formas que mudam a compra ou a medida: "Leite em pó" (antes aparecia só "Leite", e podia ser lido como leite líquido em ml), "Tomate (extrato)", "Atum (conserva em óleo)". Vale para a grade do plano e para a lista de compras.

### CHG-038 — Período da lista de compras explícito
- Data: 2026-12-26
- A lista de compras ganhou um aviso: rende 7 dias (datas da semana), N refeições para 1 pessoa, com a sugestão de comprar perecíveis em duas vezes e a orientação de avançar a semana para ver a próxima lista.

### CHG-039 — Tela de receitas redesenhada
- Data: 2026-12-26
- As receitas aparecem em uma grade de cartões com ícone da refeição, tempo de preparo, kcal por porção e macros escritos por extenso (proteína, carboidrato e gordura), além de "No seu cardápio: Almoço de sex 25/12…". Ao tocar num cartão, o detalhe com ingredientes e preparo abre abaixo.
- Todos os valores mostrados são de 1 porção, porque no cardápio a quantidade varia por dia. Antes a mesma receita podia aparecer com kcal diferentes. O texto "2 porções · P/C/G" foi substituído por rótulos claros.
- Teste no navegador: 18 de 18 ok.

### CHG-040 — Quiz com triagem de atividade física e objetivos por caminho
- Data: 2026-12-26
- **Quiz v2 (migração V11).** A versão 1 continua intacta. Logo após data de nascimento e sexo, entra a pergunta "Você pratica alguma atividade física?" (academia | caminhada | não pratico), e cada resposta abre um caminho:
  - Academia: dias de treino, horário, se faz cardio e objetivo (ganhar massa mantendo o peso, definir, manter, ganhar peso).
  - Caminhada: frequência e objetivo geral.
  - Não pratica: esforço do dia a dia (o antigo `nivel_atividade`, reescrito) e objetivo geral (perder, manter, ganhar peso).
  - A pergunta múltipla "objetivos", que não era usada no cálculo, saiu da versão 2.
- **Motor (`MotorMetas`, regras `proposta-2026-12-26`).** O objetivo do quiz passa a definir a estratégia: perda, definição (déficit de até 10%), recomposição (calorias de manutenção), manutenção e ganho (+10%). A proteína é de 2,0 g/kg para quem treina e para ganho, definição e recomposição, e de 1,6 g/kg nos demais casos. Perfis do quiz v1 continuam decidindo pela meta de peso. **Valores propostos, pendentes de validação por nutricionista.**
- **Atividade (`PlanoService.nivelAtividade`, proposta).** Academia conforme os dias de treino (+1 nível com cardio). Caminhada: 5 dias ou mais é moderado, menos é leve. Quem não treina usa o esforço do dia a dia.
- **Pré e pós-treino (`GeradorPlano.refeicoesTreino`).** Conforme o horário do treino, as refeições recebem os rótulos "· pré-treino" e "· pós-treino". No pós-treino, o gerador favorece receitas mais proteicas; no pré-treino, as com mais carboidrato.
- **Coerência.** Um peso desejado incompatível com o objetivo é recusado (`META_INCOERENTE`), no quiz e em Minha conta. Para manter ou ganhar massa, a tolerância é de 3 kg.
- **Minha conta.** É possível editar a atividade, o objetivo e os dados de treino, com campos condicionais. Campos novos são validados pela versão atual do quiz.
- **Plano.** Uma etiqueta mostra o objetivo, por exemplo "Objetivo: ganhar massa mantendo o peso".
- **Testes.** `mvnw test`: 39 ok, com 4 novos no motor. Teste de API `testar_objetivos.py`: 13 de 13 ok, cobrindo os três caminhos do quiz, recomposição a 74 kg (P 148 g, pré-treino no lanche e pós-treino no jantar), manutenção (P 118 g), recusas por incoerência e trocas em Minha conta.
- **Pendente.** Receitas novas ricas em proteína, que dependem de validação. Validação dos percentuais pelo nutricionista.

### CHG-041 — Revisão nutricional das receitas
- Data: 2026-12-27
- **Migração V12.** Mais proteína no café da manhã: pão, tapioca e cuscuz passam de 1 para 2 ovos. Frango com açafrão em porção maior. Azeite nos grelhados e nas saladas. Quibebe refeito com abóbora e carne moída. Pão de queijo inativado. Modos de preparo genéricos reescritos. 30 receitas novas: peixes, porco, peru, músculo, lagarto, fígado, camarão, ricota, tofu e leguminosas. Todas usam só alimentos da TACO.
- **Migração V13.** Azeites e óleos marcados com macros completos. Na TACO, proteína e carboidrato são "não aplicável", e a importação os deixava de fora; por isso, o gerador descartava as receitas com azeite.
- Resultado: 70 receitas ativas, todas com macros completos. Pendente de validação por nutricionista.

### CHG-042 — Motor: peso ajustado, metas pelo último peso, proteína por refeição e acompanhamento
- Data: 2026-12-27
- **Regras `proposta-2026-12-27`, pendentes de validação por nutricionista.**
- **Peso de referência (`MotorMetas.pesoReferencia`).** Com IMC acima de 30, proteína e gordura usam o peso ajustado: peso do IMC 25 mais 25% do excesso. Exemplo: 120 kg com 1,70 m passa de 192 g para 135 g de proteína. O validador passa a usar o mesmo peso.
- **Carboidrato para quem treina.** Pelo menos 3 g/kg (ISSN). Quando falta, a gordura desce até 20% das calorias.
- **Metas pelo último peso (`PlanoService.medidas`).** Ao gerar um plano, o peso usado é o último registrado em Progresso. O peso do quiz vale apenas até a primeira pesagem.
- **Acompanhamento (`Acompanhamento.avaliar`).** Tendência das medições dos últimos 21 dias, exigindo ao menos 14 dias entre a primeira e a última:

| Estratégia | Situação | Ajuste |
|---|---|---|
| Perda | perdendo mais de 1% por semana | +150 kcal |
| Perda | peso parado | −150 kcal |
| Definição | perdendo mais de 0,75% por semana | +150 kcal |
| Definição | peso subindo | −100 kcal |
| Recomposição | peso e cintura subindo | −100 kcal |
| Recomposição | peso caindo | +150 kcal |
| Recomposição | cintura caindo com peso estável | aviso de que está no rumo, sem ajuste |
| Ganho | menos de 0,5% ao mês | +150 kcal |
| Ganho | mais de 1% ao mês | −100 kcal |
| Manutenção | variação acima de 0,5% por semana | ±100 kcal |

  O piso calórico continua valendo. Os alertas aparecem nas observações do plano.
- **Revisão a cada 3 semanas.** Na tela do plano aparece "Hora da revisão", com o botão "Gerar novo plano" (`revisar` na API).
- **Proteína por refeição (`GeradorPlano.proteinaMinima`).** Mínimos por refeição, com penalidade para a receita que fica abaixo:
  - almoço e jantar: 0,3 g/kg do peso de referência, entre 20 e 40 g;
  - café da manhã: 15 g;
  - lanches: 8 g.

  A escolha também favorece receitas com mais fibra.
- **Testes.** `mvnw test`: 51 ok, com 12 novos em `AcompanhamentoTest`. `testar_objetivos.py`: 13 de 13 ok.

## CHG-043 — Quiz enxuto (versão 3) e entrada do assinante

- **Quiz versão 3 (V14).** Passa de 37 para 18 perguntas para quem não treina, e de 40 para 20 para quem faz academia. A versão 2 fica preservada, com as respostas já gravadas.
  - **Saem as perguntas invasivas:** fatores do ganho de peso (divórcio, finanças), melhor forma da vida, escadas.
  - **Saem as repetidas:** corpo atual e objetivo, variação do peso, rotina de trabalho, dia típico, energia, hábitos, vontades, onde come, o que come, acompanha calorias.
  - **Saem as que prometiam o que o plano não entrega:** culinárias, pratos, evento e data. Low carb e mediterrânea saem do tipo de alimentação.
  - **Nova ordem:** atividade e objetivo primeiro; peso e altura logo depois das preferências.
  - **Ficam todas as respostas que o plano usa**, mais as duas frases de identificação e a maior dificuldade.
- **Entrada.** Quem abre a raiz com sessão ativa vai direto à área do assinante. O botão "Entrar" fica no topo do quiz. No pagamento, um e-mail que já assina recebe o atalho "Entrar na minha conta".
- **Testes.** `mvnw test`: 53 ok. `testar_objetivos.py`: 13 de 13 ok.

## CHG-044 — Senha do assinante com 4 caracteres e usuário visível na ativação

- **Senha do assinante.** O mínimo cai de 12 para 6 caracteres, na ativação e na recuperação de senha (`ValidacaoIdentidade.validarSenhaAssinante`). Foi decisão do produto. A equipe do painel também passa a 6, protegida pela verificação em duas etapas.
- **Usuário na ativação.** A tela "Crie sua senha" mostra "Seu usuário é o seu e-mail: …". O e-mail vem de `POST /app/auth/ativar/email`, que só responde com um token de ativação válido e ainda não usado.

## CHG-045 — Preparação para produção: equipe, recuperação de senha e direitos do titular

- **Equipe no painel.** O admin vê os membros (papel e situação do 2FA) e os convites pendentes. Gera convites de nutricionista ou administrador com um link para copiar, porque ainda não há envio de e-mail, e pode revogá-los. O link abre `/convite?token=…` no painel, onde a pessoa cria nome e senha. Se o e-mail já tiver conta, o convite só acrescenta o papel; antes, o papel não era atribuído.
- **Esqueci minha senha.** O login do app ganhou o pedido de nova senha, com resposta neutra para não revelar quem tem conta, e a página `/redefinir-senha?token=…`. A fila de e-mail passa a levar o `tokenPublicId` da recuperação, como já fazia na ativação. O link só chega ao assinante quando o envio de e-mail for implantado.
- **LGPD, art. 18.** Em Minha Conta:
  - **Baixar meus dados** (`GET /app/me/dados`): JSON com conta, perfil, medições, diário, planos, assinaturas e consentimentos.
  - **Excluir minha conta** (`POST /app/me/excluir-conta`): exige a senha e que a assinatura já esteja cancelada. Apaga perfil, registros, planos e tokens, encerra as sessões e anonimiza a conta. Ficam a assinatura e os pagamentos (obrigação fiscal, sem nome e e-mail) e os consentimentos (prova).
- **Testes.** `mvnw test`: 53 ok. `testar_lgpd.py`: 12 de 12 ok.

## CHG-046 — Implantação no Plesk e conexão ao banco existente

- Data: 2026-12-27. Instalação remota autorizada pelo usuário nesta sessão.
- App em `https://vivaleve.systemmachine.com.br/`; painel em `/equipe/`; convites em `/convite`. Apache do Plesk encaminha `/app/`, `/painel/` e `/webhooks/` à API em `127.0.0.1:8091`. Configuração anterior do domínio preservada em `/root/vivaleve-instalacao/antes-instalacao/`.
- Serviço `vivaleve-api` habilitado no systemd, Java 21, perfil `hml`, Asaas sandbox, 2FA obrigatório. Envio de e-mail e plano nutricional automático continuam desabilitados conforme as restrições do pacote.
- Banco confirmado pelo usuário: `plataforma_fitness`, MariaDB local na porta 3306. Backup anterior à conexão; 14 migrações com checksums iguais ao pacote. Chave local validada nos 17 perfis cifrados, sem exposição de conteúdo. Preservados 22 usuários e 17 perfis.
- Sessões novas em `VIVALEVE_SESSION` e `VIVALEVE_SESSION_ATTRIBUTES`, preservando as tabelas de sessão existentes em minúsculas. Credenciais em `/etc/vivaleve/vivaleve.env`, acesso restrito. Pacote com segredos movido para `/root/vivaleve-instalacao/`.
- Backup diário às 03:30 no horário do servidor, script `/opt/vivaleve/backup.sh`, banco `plataforma_fitness`. Backup executado; restauração ainda não testada. O banco separado `vivaleve`, criado antes da indicação do banco correto, permanece sem uso pela aplicação.
- Corrigido o modelo de criação de banco: permissão `CREATE TEMPORARY TABLES` exigida pelas migrações V3, V8, V11 e V12.
- Verificação remota: saúde da API `UP`, sem reinicializações após a troca; app, painel, assets, CSRF app/painel e quiz atual com HTTP 200; cookies independentes `__Host-VivaApp` e `__Host-VivaPainel` com Secure; actuator externo bloqueado (403); site principal com HTTP 200. Login de usuário e checkout completo não testados nesta instalação.

## CHG-047 — Cores e contraste do quiz

- Data: 2026-12-27. Atualização local e publicação autorizadas pelo usuário.
- Quiz com fundo menta/pêssego, marca e ações em verde esmeralda, cartões com borda verde, indicadores de seleção e estado marcado explícito (`aria-pressed`). Progresso com semântica acessível, foco visível e respeito à preferência por movimento reduzido. Estilos limitados ao quiz, sem alterar a paleta das áreas de login e assinante.
- Build `corepack pnpm --filter @vivaleve/app build` aprovado; `git diff --check` aprovado. Contrastes calculados: botão branco/esmeralda 5,48:1; texto dos cartões acima de 10:1; link Entrar 7,68:1. Inspeção visual em navegador não realizada neste ambiente.
- Publicado apenas o frontend em `vivaleve.systemmachine.com.br`; backup anterior em `/root/vivaleve-instalacao/antes-instalacao/visual-quiz-20261227-213925.tar.gz`. Assets públicos conferidos byte a byte com os arquivos publicados; site, painel, quiz e CSRF dos dois contextos com HTTP 200, API ativa.

## CHG-048 — Navegação e possíveis abandonos do quiz sem e-mail

- Data: 2026-12-28. Implementação local e publicação remota solicitadas pelo usuário.
- Eventos de exibição/clique por etapa, deduplicados por sessão. Resposta confirmada no backend; não armazena opção, conteúdo digitado, IP ou e-mail nos eventos. Identificação técnica usa a sessão já existente. Cliques não impedem responder se o evento de medição falhar.
- V15 cria `quiz_navegacao`, exclusão em cascata com a sessão. Relatório agregado das sessões retidas iniciadas nos últimos 7 dias; sem reconstrução de visualizações antigas. Possível abandono após 30 minutos sem atividade, retirado quando o visitante retorna. Perguntas condicionais não são tratadas como perdas lineares.
- Painel da equipe, após login/2FA: seção “Onde os visitantes param no quiz”, com iniciadas, concluídas, ativas, encerradas, possíveis abandonos e taxa de conclusão. Por etapa: viram, clicaram, responderam, pararam e tempo médio observado até responder. Sem lista de pessoas ou respostas.
- Verificação: 55 testes JUnit aprovados, builds dos dois frontends aprovados, consulta do relatório executada no MariaDB local. Testes reais local/remoto: duas exibições geram uma linha, clique registrado sem e-mail, resposta marcada, etapa inválida rejeitada localmente, relatório sem login com 403; sessões sintéticas removidas após a verificação. Não foi executado login real de equipe nesta implantação.
- API local reiniciada e V15 aplicada no banco local `vivaleve`; backup antes da migração na pasta temporária `vivaleve-navegacao`. Em produção de hospedagem, perfil segue `hml`, banco `plataforma_fitness`, backup completo em `/root/vivaleve-instalacao/navegacao-20261228-102835/`. V15 aplicada com sucesso, permissões de DDL concedidas somente durante a migração e revogadas depois. Site/painel/assets com HTTP 200, API ativa sem reinicializações; 22 usuários e 17 perfis preservados.
