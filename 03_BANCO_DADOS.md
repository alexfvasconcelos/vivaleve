# 03 — BANCO DE DADOS E PERSISTÊNCIA

## 1. Regras gerais

- MariaDB é a fonte persistente de verdade.
- Flyway é o único mecanismo de alteração de esquema.
- InnoDB e `utf8mb4`.
- Datas armazenadas em UTC, com configuração explícita da aplicação/conexão.
- PK interna numérica e identificador público não sequencial quando necessário.
- Definir PK, FK, UNIQUE, NOT NULL, CHECK e índices conscientemente.
- Não usar exclusão em cascata para auditoria, financeiro ou evidência legal.
- Não alterar migrations já aplicadas em ambientes compartilhados.
- Testar migrations em banco vazio e em atualização sequencial.

## 2. Domínios de dados previstos

- Identidade: usuário, papéis, perfil pessoal, tokens, convites.
- Sessões: metadados, contexto, revogação e dispositivos.
- Privacidade: textos versionados, eventos de consentimento e vínculos.
- Comercial: produtos, assinaturas, pagamentos, eventos e reembolsos.
- Nutrição: alimentos, nutrientes, versões, receitas e ingredientes.
- Planos: gerações, itens, validações, aprovações e snapshots.
- Acompanhamento: diário, refeições, métricas e avaliações.
- Operação: auditoria, outbox, notificações e tarefas.

## 3. Etapa atual — identidade

Entidades candidatas para a primeira etapa:
- `usuario`;
- `usuario_papel`;
- `perfil_usuario`;
- `token_conta`;
- `convite_equipe`;
- `usuario_totp`;
- `codigo_recuperacao_2fa`;
- `sessao_usuario` (metadados, não substitui Spring Session JDBC);
- `dispositivo_usuario`;
- `auditoria_evento`;
- `consentimento_texto`;
- `consentimento`;
- `consentimento_vinculo`;
- `outbox_mensagem`.

A IA deve confirmar cada entidade contra requisitos existentes, evitar tabelas redundantes e entregar dicionário de dados/diagrama ER antes de considerar o modelo aprovado.

### 3.1 Migration V1 — `V1__identidade_fundacao.sql`

Aplicada via Flyway em MariaDB `10.4.32-MariaDB` (banco `vivaleve`), com `ddl-auto: validate` confirmado na inicialização da aplicação. Todas as tabelas `InnoDB`, `utf8mb4_unicode_ci`, datas em `DATETIME(6)` UTC e FKs `ON DELETE RESTRICT`.

| Tabela | Identificador público | Colunas principais | Restrições e índices |
|---|---|---|---|
| `usuario` | `public_id CHAR(36)` | `email`, `senha_hash`, `estado`, `tentativas_falha`, `bloqueado_ate`, `criado_em`, `atualizado_em`, `ativado_em`, `bloqueado_em`, `encerrado_em`, `versao` | `UNIQUE(public_id)`, `UNIQUE(email)`, `CHECK estado IN ('pendente_ativacao','ativa','bloqueada','encerrada')`, `CHECK tentativas_falha >= 0` |
| `usuario_papel` | — | `usuario_id`, `papel`, `atribuido_por_usuario_id`, `atribuido_em` | `UNIQUE(usuario_id,papel)`, `CHECK papel IN ('membro','nutricionista','admin')`, FK para `usuario` |
| `perfil_usuario` | — | `usuario_id`, `nome`, `criado_em`, `atualizado_em` | `UNIQUE(usuario_id)`, FK para `usuario` |
| `token_conta` | `public_id CHAR(36)` | `usuario_id`, `tipo`, `token_hash CHAR(64)`, `criado_em`, `expira_em`, `usado_em`, `ip_hash`, `user_agent_hash` | `UNIQUE(token_hash)`, `CHECK tipo IN ('ativacao','recuperacao_senha')`, `CHECK expira_em > criado_em`, índice `(usuario_id,tipo,criado_em DESC)` |
| `convite_equipe` | `public_id CHAR(36)` | `email`, `papel`, `token_hash`, `convidado_por_usuario_id`, `criado_em`, `expira_em`, `aceito_em`, `revogado_em` | `UNIQUE(token_hash)`, `CHECK papel IN ('nutricionista','admin')`, `CHECK expira_em > criado_em`, índice `(email,criado_em DESC)` |
| `dispositivo_usuario` | — | `usuario_id`, `rotulo`, `fingerprint_hash CHAR(64)`, `criado_em`, `visto_por_ultimo_em`, `revogado_em` | índice `(usuario_id,fingerprint_hash)` |
| `usuario_totp` | — | `usuario_id`, `segredo_cifrado VARBINARY(512)`, `chave_versao`, `ultimo_passo`, `criado_em`, `ativado_em`, `revogado_em` | `UNIQUE(usuario_id)` |
| `codigo_recuperacao_2fa` | — | `usuario_id`, `codigo_hash CHAR(64)`, `criado_em`, `usado_em` | `UNIQUE(codigo_hash)` |
| `sessao_usuario` | `sessao_id_hash CHAR(64)` | `usuario_id`, `dispositivo_id`, `contexto`, `fator2_concluido`, `criado_em`, `expira_em`, `revogada_em`, `ip_hash`, `user_agent_hash` | `CHECK contexto IN ('app','painel')`, índice `(usuario_id,contexto,revogada_em)`; metadados, não substitui Spring Session JDBC |
| `auditoria_evento` | — | `ocorrido_em`, `tipo`, `resultado`, `contexto`, `ator_usuario_id`, `sujeito_usuario_id`, `ip_hash`, `detalhes JSON` | `CHECK resultado IN ('sucesso','falha','bloqueado')`, `CHECK (ator_usuario_id IS NOT NULL OR sujeito_usuario_id IS NOT NULL)`, índices `(ocorrido_em DESC)` e `(sujeito_usuario_id,ocorrido_em DESC)` |
| `consentimento_texto` | `(codigo,versao)` | `titulo`, `conteudo TEXT`, `base_legal`, `obrigatorio`, `criado_em` | `CHECK versao > 0`; nenhum texto semântico inserido sem validação jurídica |
| `consentimento` | `public_id CHAR(36)` | `usuario_id`, `sessao_anonima_id_hash`, `consentimento_texto_id`, `aceito`, `registrado_em`, `ip_hash` | `CHECK` exatamente um sujeito (`usuario_id` OU `sessao_anonima_id_hash`), índice `(usuario_id,consentimento_texto_id,registrado_em DESC)` |
| `consentimento_vinculo` | — | `consentimento_id`, `usuario_id`, `vinculado_em` | `UNIQUE(consentimento_id)`; não altera o evento original |
| `outbox_mensagem` | — | `tipo`, `destino`, `payload JSON`, `status`, `tentativas`, `proxima_tentativa_em`, `criado_em`, `enviado_em`, `ultimo_erro` | `CHECK status IN ('pendente','enviada','falha')`, `CHECK tentativas >= 0`, índice `(status,proxima_tentativa_em)`; `payload` não contém tokens em claro |
| `bootstrap_controle` | `id = 1` | `executado`, `executado_em`, `ator_usuario_id` | `CHECK id = 1`; `INSERT (1, FALSE)` na V1; lock pessimista no bootstrap |

### 3.2 Diagrama ER (Etapa 01)

```mermaid
erDiagram
    USUARIO ||--o{ USUARIO_PAPEL : possui
    USUARIO ||--o| PERFIL_USUARIO : "perfil 1:1"
    USUARIO ||--o{ TOKEN_CONTA : "ativacao/recuperacao"
    USUARIO ||--o{ CONVITE_EQUIPE : "convidou"
    USUARIO ||--o{ DISPOSITIVO_USUARIO : "dispositivos"
    USUARIO ||--o| USUARIO_TOTP : "segredo 2FA"
    USUARIO ||--o{ CODIGO_RECUPERACAO_2FA : "recuperacao 2FA"
    USUARIO ||--o{ SESSAO_USUARIO : "metadados de sessao"
    DISPOSITIVO_USUARIO ||--o{ SESSAO_USUARIO : "dispositivo"
    USUARIO ||--o{ AUDITORIA_EVENTO : "ator/sujeito"
    USUARIO ||--o{ CONSENTIMENTO : "evento de consentimento"
    CONSENTIMENTO_TEXTO ||--o{ CONSENTIMENTO : "versao apresentada"
    CONSENTIMENTO ||--o| CONSENTIMENTO_VINCULO : "vinculacao posterior"
    USUARIO ||--o{ CONSENTIMENTO_VINCULO : "vinculado a"
    USUARIO ||--o| BOOTSTRAP_CONTROLE : "executado por"

    USUARIO {
        BIGINT id PK
        CHAR public_id UK
        VARCHAR email UK
        VARCHAR senha_hash
        VARCHAR estado
    }
    USUARIO_PAPEL {
        BIGINT id PK
        BIGINT usuario_id FK
        VARCHAR papel
        BIGINT atribuido_por_usuario_id FK
    }
    PERFIL_USUARIO {
        BIGINT id PK
        BIGINT usuario_id FK,UK
        VARCHAR nome
    }
    TOKEN_CONTA {
        BIGINT id PK
        CHAR public_id UK
        BIGINT usuario_id FK
        VARCHAR tipo
        CHAR token_hash UK
        DATETIME expira_em
        DATETIME usado_em
    }
    CONVITE_EQUIPE {
        BIGINT id PK
        CHAR public_id UK
        VARCHAR email
        VARCHAR papel
        CHAR token_hash UK
        BIGINT convidado_por_usuario_id FK
    }
    USUARIO_TOTP {
        BIGINT id PK
        BIGINT usuario_id FK,UK
        VARBINARY segredo_cifrado
        VARCHAR chave_versao
        BIGINT ultimo_passo
    }
    CODIGO_RECUPERACAO_2FA {
        BIGINT id PK
        BIGINT usuario_id FK
        CHAR codigo_hash UK
        DATETIME usado_em
    }
    SESSAO_USUARIO {
        BIGINT id PK
        BIGINT usuario_id FK
        BIGINT dispositivo_id FK
        VARCHAR contexto
        CHAR sessao_id_hash UK
        BOOLEAN fator2_concluido
    }
    AUDITORIA_EVENTO {
        BIGINT id PK
        DATETIME ocorrido_em
        VARCHAR tipo
        VARCHAR resultado
        BIGINT ator_usuario_id FK
        BIGINT sujeito_usuario_id FK
        JSON detalhes
    }
    CONSENTIMENTO_TEXTO {
        BIGINT id PK
        VARCHAR codigo
        INT versao
        VARCHAR base_legal
    }
    CONSENTIMENTO {
        BIGINT id PK
        CHAR public_id UK
        BIGINT usuario_id FK
        CHAR sessao_anonima_id_hash
        BIGINT consentimento_texto_id FK
        BOOLEAN aceito
    }
    CONSENTIMENTO_VINCULO {
        BIGINT id PK
        BIGINT consentimento_id FK,UK
        BIGINT usuario_id FK
    }
    OUTBOX_MENSAGEM {
        BIGINT id PK
        VARCHAR tipo
        VARCHAR destino
        JSON payload
        VARCHAR status
    }
    BOOTSTRAP_CONTROLE {
        BIGINT id PK
        BOOLEAN executado
        BIGINT ator_usuario_id FK
    }
```

## 4. Regras de integridade importantes

- E-mail normalizado e único.
- Um perfil pessoal por usuário, se essa cardinalidade for confirmada.
- Papéis únicos por usuário/papel.
- Consentimento deve referenciar exatamente um sujeito: usuário OU sessão anônima, nunca ambos ou nenhum.
- Eventos de consentimento são imutáveis; revogação gera novo evento.
- Tokens são armazenados como hash, nunca em texto puro.
- Sessões em `SPRING_SESSION` (Spring Session JDBC) são autoritativas; tabela relacional mantém metadados de gestão/auditoria.
- Dados de planos e alimentos precisam de versionamento/snapshot para preservar histórico.
- Toda consulta/alteração de dados privados deve verificar propriedade no backend.

## 5. Limites

Não criar agora tabelas de quiz, pagamentos, Asaas, alimentos, motor nutricional, plano alimentar ou acompanhamento apenas porque aparecem no mapa futuro. Cada domínio será modelado na sua etapa, após especificação e aprovação.

## Navegação do quiz — CHG-048, 28/12/2026

Migração `V15__quiz_navegacao.sql`, autorizada nesta etapa: tabela `quiz_navegacao`, chave primária `(quiz_sessao_id, etapa)`, FK para `quiz_sessao` com `ON DELETE CASCADE`. Campos: `exibida`, `visualizada_em`, `ultima_em`, `respondida_em` e contador limitado de cliques. Não guarda e-mail, IP, opção escolhida ou texto digitado. `exibida` distingue exibição confirmada pelo frontend de resposta recebida sem evento de exibição, inclusive altura/peso na mesma tela. A exclusão ou expiração da sessão apaga sua navegação.

O relatório agregado usa sessões retidas iniciadas nos últimos 7 dias e estima abandono após 30 minutos sem atividade. O retorno do navegador retira a classificação; sessões concluídas ou encerradas não contam como abandono. A medição não reconstrói visualizações anteriores à implantação nem combina sua janela com os contadores históricos `quiz_contador`.

Não coletar CPF na etapa de identidade sem requisito confirmado. Dados reais não devem ser usados em testes.
