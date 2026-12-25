# 05 — MODELO COMERCIAL, PREVIEW E PAGAMENTOS

## 1. Decisões comerciais registradas

- Modelo comercial: B2C.
- Estratégia de implantação: `both`.
- Pagamentos: `both`.
- Experimentação: `preview`.

Esses termos devem ser preservados como decisões do responsável pelo produto. Se o significado operacional exato de `both` não estiver definido no documento original disponível à IA, ela deve localizar a definição aprovada ou pedir esclarecimento — não reinterpretar.

## 2. Preview

`preview` significa experiência de prévia antes da contratação, conforme a jornada aprovada.

Não presumir:
- trial de assinatura;
- acesso gratuito por determinado número de dias;
- geração gratuita de plano completo;
- acesso gratuito a funcionalidades pagas.

Limites do que é exibido, dados coletados, momento de cadastro e chamada para compra precisam seguir a especificação de produto aprovada.

## 3. Pagamentos

As modalidades previstas devem ser confirmadas na configuração/conta Asaas e na regra comercial final. Não afirmar que toda modalidade está habilitada sem verificação.

A integração futura deverá contemplar:
- idempotência;
- referência externa e interna;
- eventos/webhooks autenticados;
- reprocessamento seguro;
- conciliação;
- falhas e estados pendentes;
- cancelamento e reembolso;
- auditoria;
- política de acesso vinculada ao estado contratual/financeiro.

Não implementar integração Asaas durante a Etapa 01.

## 4. Assinaturas

As regras de:
- preço;
- periodicidade;
- renovação;
- inadimplência;
- cancelamento;
- reembolso;
- período de acesso após cancelamento;
- mudança de plano;
- chargeback;

devem ser lidas no planejamento comercial aprovado. Se ausentes, são pendências de produto e não podem ser inventadas pela IA.

## 5. Conversão e conta

A criação de conta após compra deve ser idempotente, vinculada à referência única do checkout/compra e não pode duplicar usuário em reprocessamento.

Conta bloqueada/encerrada não deve ser reativada automaticamente sem regra aprovada.

## 6. Limites do MVP

Priorizar venda e assinatura simples. Não construir multiempresa B2B, gestão de clínicas ou funcionalidades corporativas sem mudança explícita de escopo.

## 7. Vitrine de oferta (CHG-010)

| Plano | Preço | Período |
|---|---|---|
| Mensal | R$ 39,90 | 1 mês |
| Trimestral (destaque) | R$ 99,90 | 3 meses |
| Anual | R$ 299,90 | 12 meses |

Sem teste gratuito; renovação automática pelo mesmo valor; direito de arrependimento de 7 dias após o primeiro pagamento. Valores em `plano_comercial` (versionado). Exibição apenas, sem cobrança, até a etapa comercial ser autorizada.

## 8. Checkout (CHG-013)

Assinatura criada no Asaas com forma de pagamento escolhida pela pessoa na página do Asaas (Pix, boleto ou cartão). Liberação somente com pagamento confirmado (`RECEIVED`, `CONFIRMED`, `RECEIVED_IN_CASH`). Confirmação por consulta ativa e por webhook autenticado; processamento idempotente e sem regressão de estado. Ambiente atual: sandbox.
