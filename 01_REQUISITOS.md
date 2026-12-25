# 01 — REQUISITOS DO VIVALEVE

**Autoridade:** requisitos funcionais e não funcionais do produto.  
**Status:** baseline inicial consolidada; detalhes não especificados permanecem pendentes.

## 1. Produto e público

- Produto digital Vivaleve.
- Modelo comercial inicial B2C.
- O MVP deve priorizar uma experiência simples de aquisição, contratação, ativação e uso.
- Não implementar funcionalidades B2B/multiempresa no MVP sem aprovação explícita.

## 2. Princípios funcionais

1. O usuário deve compreender o valor do produto antes de contratar.
2. A prévia (`preview`) não deve ser confundida com período gratuito de assinatura.
3. A criação/ativação da conta deve estar integrada ao fluxo comercial aprovado.
4. O assinante deve acessar somente seus próprios dados.
5. A equipe deve acessar somente as informações necessárias à sua função.
6. Funcionalidades clínicas/nutricionais devem respeitar as regras aprovadas e os limites de atuação profissional.
7. Toda funcionalidade deve possuir critérios de aceite verificáveis.
8. **O quiz é público**: o visitante responde sem login e sem conta (CHG-004). A sessão do quiz é anônima; a conta só é criada no fluxo comercial aprovado.

## 3. Domínios previstos

- Identidade e contas.
- Aquisição e quiz.
- Comercial e assinaturas.
- Pagamentos e conciliação.
- Base de alimentos e receitas.
- Avaliação e motor nutricional.
- Geração e histórico de planos.
- Acompanhamento e diário alimentar.
- Administração e operação.
- Privacidade e auditoria.

A existência de um domínio no mapa não autoriza implementá-lo antes de sua etapa.

## 4. Requisitos não funcionais

- Segurança por padrão.
- Isolamento de dados por proprietário.
- Integridade transacional.
- Rastreabilidade de alterações relevantes.
- Acessibilidade e responsividade.
- Testes automatizados proporcionais ao risco.
- Observabilidade sem exposição de dados sensíveis.
- Backups e procedimento de recuperação antes da produção.
- Compatibilidade entre ambiente local Windows e destino Linux.

## 5. Critérios gerais de qualidade

Uma funcionalidade não está concluída apenas porque a tela foi criada. Deve haver:
- regra de negócio definida;
- validação no backend;
- autorização no backend;
- tratamento de erros e estados vazios;
- persistência correta, quando aplicável;
- testes adequados;
- documentação operacional quando necessária.

## 6. Pendências de produto

A IA deve localizar a definição completa nos documentos existentes antes de decidir:
- detalhamento de `both` para estratégia de implantação;
- conteúdo e limites exatos do preview;
- jornadas completas do quiz (o acesso público já está decidido; perguntas, ordem, coleta de dados e prévia continuam pendentes);
- regras clínicas e nutricionais;
- planos comerciais, preços, periodicidade e cancelamento;
- políticas de reembolso;
- limites de atuação e revisão pelo nutricionista.

Não preencher lacunas com suposições.
