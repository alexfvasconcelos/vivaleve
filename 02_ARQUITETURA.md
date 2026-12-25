# 02 — ARQUITETURA E DECISÕES TÉCNICAS

## 1. Estilo arquitetural

- Backend em monólito modular.
- Frontends separados por contexto de uso.
- Um backend/API compartilhado.
- Não adotar microserviços no MVP.
- Não antecipar infraestrutura de escala que não seja necessária ao lançamento.

## 2. Stack aprovada como baseline

| Camada | Tecnologia |
|---|---|
| Backend | Java 21 |
| Framework backend | Spring Boot 3 |
| Frontend | React 19 + TypeScript |
| Bundler/dev server | Vite |
| CSS | Tailwind CSS 4 |
| Workspace JS | pnpm |
| Banco relacional | MariaDB |
| Migrações | Flyway |
| Sessões | Spring Session JDBC no MariaDB (sem Redis — CHG-003) |
| Build Java | Maven Wrapper |
| Controle de versão | Git |
| CI | GitHub Actions, sem Docker |

As versões minor/patch devem ser fixadas nos arquivos de build e lockfiles. Não atualizar dependências por iniciativa própria durante uma etapa.

## 3. Aplicações e domínios

Domínios planejados:
- `www` — site comercial, se mantido no escopo do MVP.
- `app` — experiência do assinante.
- `painel` — administração e equipe.
- `api` — backend compartilhado.

Os domínios definitivos, DNS, CORS e certificados dependem da configuração real de hospedagem. Não codificar domínios de produção sem confirmação.

## 4. Ambiente de desenvolvimento

- Windows como ambiente principal.
- MariaDB instalado e executado diretamente no Windows.
- Backend e frontends executados como processos locais.
- Sem Redis: sessões e limites de tentativa ficam no MariaDB.
- Nenhuma dependência operacional de Docker.

## 5. Implantação futura

Servidor Linux/VPS, sem containers:
- backend empacotado em JAR;
- frontends compilados como arquivos estáticos;
- Nginx como proxy reverso/servidor estático;
- backend como serviço systemd;
- MariaDB instalado/gerenciado no servidor;
- TLS/HTTPS;
- segredos fora do repositório.

A publicação é etapa posterior e exige autorização.

## 6. Estrutura modular sugerida

A IA deve respeitar o padrão que já existir no repositório. Se o projeto estiver vazio, propor estrutura equivalente a:
- `identidade`;
- `perfil`;
- `compartilhado`;
- futuros módulos comerciais, nutricionais e de acompanhamento.

Não criar módulos vazios sem necessidade.

## 7. Decisões arquiteturais e ADRs

O registro oficial de ADRs deve ficar neste documento ou em seção/arquivo claramente indicado e único. Antes de codificar, a IA deve reconciliar os identificadores já citados em documentos anteriores.

**Não afirmar que ARQ-001 a ARQ-023 existem se os registros correspondentes não estiverem efetivamente documentados.** Recuperar as decisões originais; se não forem localizadas, marcar os identificadores como não confirmados e solicitar validação. Não inventar conteúdo para preencher numeração.

## 8. Proibições operacionais nesta fase

Não usar:
- Docker;
- Docker Compose;
- Dockerfile;
- imagens de container;
- Testcontainers;
- registry de imagens.

Não substituir o armazenamento JDBC de sessão por memória para simular teste de sessão real.
