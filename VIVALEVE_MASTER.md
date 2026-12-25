# VIVALEVE — MASTER DO PROJETO

**Status:** documento-índice oficial  
**Produto:** Vivaleve  
**Modelo comercial:** B2C no lançamento  
**Estratégia de implantação:** `both`  
**Pagamentos previstos:** Pix e cartão/boleto conforme disponibilidade e regras aprovadas do Asaas  
**Experimentação:** `preview` — prévia antes da contratação, sem presumir período gratuito de assinatura  
**Ambiente de desenvolvimento:** Windows, sem Docker  
**Destino futuro:** VPS/servidor Linux, sem Docker

## 1. Finalidade e autoridade

Este é o índice central do projeto. Ele não substitui os documentos especializados: direciona a IA ao arquivo necessário para cada tarefa.

Documentos oficiais:
- `01_REQUISITOS.md` — o que o produto deve fazer.
- `02_ARQUITETURA.md` — como o sistema será estruturado e quais tecnologias foram escolhidas.
- `03_BANCO_DADOS.md` — modelo de dados e regras de persistência.
- `04_SEGURANCA.md` — autenticação, autorização, privacidade e controles.
- `05_COMERCIAL.md` — aquisição, preview, vendas, assinaturas e pagamentos.
- `06_EXECUCAO.md` — etapas, entregáveis e critérios de aceite.
- `COMANDOS.md` — instruções operacionais para desenvolvimento e publicação.
- `CONTROLE_ALTERACOES.md` — registro de mudanças aprovadas.

**Hierarquia:** requisitos e decisões específicas do produto prevalecem sobre sugestões genéricas da IA. `COMANDOS.md` não pode alterar requisitos ou arquitetura. Em conflito entre documentos, não escolher silenciosamente: registrar o conflito e pedir decisão.

## 2. Regras obrigatórias para a IA

1. Antes de cada tarefa, ler este MASTER e somente os documentos especializados diretamente relacionados.
2. Não reler todos os documentos sem necessidade.
3. Antes de alterar código, inspecionar o repositório e o estado atual da implementação.
4. Não duplicar funcionalidades já existentes.
5. Não inventar regras de produto, clínicas, financeiras ou jurídicas.
6. Não alterar decisões aprovadas sem registrar impacto e obter autorização.
7. Não utilizar Docker, Docker Compose, Dockerfile, imagens de containers ou Testcontainers nesta fase.
8. Desenvolver e testar localmente no Windows com MariaDB instalado diretamente no sistema.
9. Não publicar na VPS Linux sem autorização expressa.
10. Só declarar uma tarefa concluída com evidência de build/testes aplicáveis.
11. Em caso de dúvida que afete segurança, dados, pagamentos, saúde, privacidade ou comportamento do usuário, interromper somente o ponto afetado e solicitar decisão.
12. Não criar novos documentos de planejamento concorrentes. Atualizar o documento especializado correspondente e registrar a mudança em `CONTROLE_ALTERACOES.md`.

## 3. Decisões de produto atualmente estabelecidas

- Lançamento B2C.
- Estratégia de implantação `both`, conforme definição comercial já registrada; detalhes operacionais devem permanecer alinhados ao plano aprovado.
- Pagamentos `both`, sujeitos à confirmação das modalidades habilitadas na conta/produto Asaas.
- Experimentação `preview`: o usuário pode visualizar uma prévia antes da contratação; isso não significa trial gratuito de assinatura.
- A experiência comercial deve ser prática para venda e assinatura, permitindo evolução posterior.
- O MVP não deve antecipar uma plataforma B2B/multiempresa.
- Quiz público: o visitante responde sem login e sem conta (CHG-004).

Ver `05_COMERCIAL.md` para regras e limites.

## 4. Arquitetura resumida

- Backend: Java 21 + Spring Boot 3.
- Frontends: React 19 + TypeScript + Vite.
- Estilos: Tailwind CSS 4.
- Workspace JavaScript: pnpm.
- Persistência: MariaDB + Flyway.
- Sessões: MariaDB (Spring Session JDBC). Sem Redis.
- Backend em monólito modular.
- Frontends separados para aplicativo do assinante e painel administrativo/equipe.
- Desenvolvimento local sem Docker.
- Publicação futura em Linux por JAR, arquivos estáticos, systemd e Nginx.

Ver `02_ARQUITETURA.md` e `04_SEGURANCA.md`.

## 5. Escopo de execução atual

A primeira etapa é a fundação técnica e de identidade: repositório, ambiente, contas, perfis mínimos, papéis, convites, autenticação, sessões, 2FA para equipe, auditoria, consentimentos e testes.

**Quiz autorizado (CHG-005):** a etapa "quiz, aquisição e conversão" está autorizada para especificação e implementação. O quiz é público (CHG-004). Antes de codificar, a especificação da etapa deve ser registrada em `06_EXECUCAO.md`; o que nela estiver marcado como PENDENTE DE CONFIRMAÇÃO não pode ser implementado.

**Etapa 03 autorizada em modo de teste (CHG-018, CHG-019, CHG-021):** perfil, TACO, receitas iniciais, motor de metas e plano alimentar automático. Regras e receitas pendentes de validação por nutricionista; em `prod`/`hml` o plano não é gerado até a validação.

**Etapa comercial autorizada (CHG-010, CHG-013):** vitrine de planos e checkout pelo Asaas **em sandbox**. Produção exige nova autorização. Cancelamento, reembolso e renovação ainda não implementados.

Não iniciar motor nutricional, catálogo de alimentos, geração de planos ou B2B antes das respectivas especificações e autorização das etapas.

Ver `06_EXECUCAO.md`.

## 6. Como a IA deve selecionar documentos

| Tipo de tarefa | Documentos a consultar |
|---|---|
| Nova funcionalidade ou regra | MASTER + 01 + módulo afetado |
| Arquitetura/stack/infraestrutura | MASTER + 02 |
| Tabelas, migrations, relacionamentos | MASTER + 03 + módulo afetado |
| Login, permissões, privacidade | MASTER + 04 + 03 |
| Vendas, preview, assinatura, pagamento | MASTER + 05 + 01; consultar 04 se envolver dados/acesso |
| Planejar ou executar etapa | MASTER + 06 + documentos do domínio |
| Comandos locais ou deploy | MASTER + COMANDOS + 02 |
| Alterar decisão aprovada | MASTER + documento de origem + CONTROLE_ALTERACOES |

A tabela é orientação mínima. Se uma tarefa atravessar módulos, consultar todos os documentos diretamente afetados.

## 7. Regra de congelamento

Uma etapa aprovada fica congelada. Reabrir somente diante de:
- erro comprovado;
- falha reproduzível;
- vulnerabilidade;
- conflito com requisito aprovado;
- obrigação legal/profissional;
- limitação técnica demonstrada;
- mudança expressa de escopo.

Não propor revisões hipotéticas repetidas nem gerar novas versões sem necessidade.

## 8. Estado documental

Este conjunto é a estrutura modular inicial para a pasta raiz. Antes de codificar, a IA deve conferir os documentos existentes no repositório e reconciliar eventuais regras mais recentes. Itens marcados como **PENDENTE DE CONFIRMAÇÃO** não podem ser tratados como decisão aprovada.
