import { useEffect, useState } from 'react';
import { requisitar } from './api';
import Checkout from './Checkout';

interface Plano {
  codigo: string;
  nome: string;
  meses: number;
  precoCentavos: number;
  precoMensalCentavos: number;
  precoDiaCentavos: number;
  destaque: boolean;
}

const BENEFICIOS = [
  'Plano alimentar personalizado com suas metas',
  'Receitas que respeitam suas preferências e restrições',
  'Lista de compras gerada a partir do seu plano',
  'Diário alimentar para registrar o que você come',
  'Acompanhamento do seu peso, medidas e progresso'
];

const PERGUNTAS = [
  {
    pergunta: 'Como recebo meu plano?',
    resposta: 'Depois da confirmação do pagamento, você cria sua senha e acessa o plano no aplicativo Vivaleve.'
  },
  {
    pergunta: 'O plano substitui um nutricionista?',
    resposta:
      'Não. É uma orientação geral calculada a partir das suas respostas. Casos que exigem cuidado especial passam pela revisão de um nutricionista.'
  },
  {
    pergunta: 'Como cancelo?',
    resposta:
      'Pela página de assinatura no aplicativo, a qualquer momento. Depois do cancelamento, você mantém o acesso até o fim do período pago.'
  }
];

function reais(centavos: number) {
  return (centavos / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}

function periodo(meses: number) {
  return meses === 1 ? 'mês' : `${meses} meses`;
}

// Vitrine de oferta após o quiz (CHG-010). Sem cobrança: o botão de assinar fica "em breve".
// Proibido aqui: cronômetro, preço "de/por", teste grátis, antes/depois, depoimentos (06 §9.1).
export default function Oferta({
  respostas,
  imc,
  aoRefazer
}: {
  respostas: Record<string, unknown>;
  imc?: number;
  aoRefazer: () => void;
}) {
  const [planos, setPlanos] = useState<Plano[]>([]);
  const [escolhido, setEscolhido] = useState('');
  const [checkout, setCheckout] = useState(false);

  useEffect(() => {
    // Funil anônimo (CHG-012): falha no envio do evento nunca bloqueia a tela.
    requisitar('/app/oferta/eventos', 'POST', { tipo: 'oferta_vista' }).catch(() => undefined);
    requisitar<Plano[]>('/app/oferta/planos').then((lista) => {
      setPlanos(lista);
      setEscolhido(lista.find((p) => p.destaque)?.codigo ?? lista[0]?.codigo ?? '');
    });
  }, []);

  const plano = planos.find((p) => p.codigo === escolhido);
  const pesoAtual = respostas.peso_atual as number | undefined;
  const pesoDesejado = respostas.peso_desejado as number | undefined;
  const numero = (n: number) => String(n).replace('.', ',');

  if (checkout && plano) {
    return <Checkout plano={plano.codigo} nomePlano={plano.nome} aoVoltar={() => setCheckout(false)} />;
  }

  return (
    <div className="space-y-6">
      <section className="space-y-5 rounded-cartao bg-white p-6">
        <div className="text-center">
          <p className="text-sm text-texto-2">Seu plano personalizado</p>
          <h2 className="text-2xl font-semibold leading-snug">Coma bem, no seu ritmo</h2>
        </div>
        {pesoAtual != null && pesoDesejado != null && (
          <div className="space-y-2">
            <div className="flex items-end justify-between">
              <div>
                <p className="text-xs text-texto-2">Hoje</p>
                <p className="text-xl font-semibold">{numero(pesoAtual)} kg</p>
              </div>
              <span aria-hidden className="pb-1 text-texto-3">→</span>
              <div className="text-right">
                <p className="text-xs text-texto-2">Sua meta</p>
                <p className="text-xl font-semibold">{numero(pesoDesejado)} kg</p>
              </div>
            </div>
          </div>
        )}
        {imc != null && (
          <p className="text-center text-sm text-texto-2">
            IMC atual: <span className="font-semibold text-texto">{numero(imc)}</span>
          </p>
        )}
      </section>

      <section className="space-y-3">
        <h2 className="text-center text-xl font-semibold">Escolha seu plano</h2>
        {planos.map((p) => {
          const selecionado = escolhido === p.codigo;
          const mensal = planos.find((x) => x.meses === 1);
          const economia = mensal && p.meses > 1
            ? Math.round((1 - p.precoMensalCentavos / mensal.precoMensalCentavos) * 100)
            : 0;
          return (
            <button
              key={p.codigo}
              type="button"
              role="radio"
              aria-checked={selecionado}
              onClick={() => setEscolhido(p.codigo)}
              className={`flex w-full items-center gap-4 rounded-cartao border-2 bg-white p-4 text-left transition ${selecionado ? 'border-primaria' : 'border-transparent'}`}
            >
              <span
                aria-hidden
                className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full border-2 ${selecionado ? 'border-primaria bg-primaria' : 'border-superficie-alt'}`}
              >
                {selecionado && <span className="text-xs font-bold">✓</span>}
              </span>
              <span className="min-w-0 flex-1">
                <span className="flex flex-wrap items-center gap-2">
                  <span className="font-semibold">{p.nome}</span>
                  {p.destaque && (
                    <span className="rounded-etiqueta bg-destaque-suave px-2 py-0.5 text-xs font-medium">
                      Recomendado
                    </span>
                  )}
                </span>
                <span className="block text-sm text-texto-2">
                  {reais(p.precoCentavos)} a cada {periodo(p.meses)}
                  {economia > 0 && ` · ${economia}% menos que o mensal`}
                </span>
              </span>
              <span className="shrink-0 text-right">
                <span className="block text-xl font-semibold">{reais(p.precoMensalCentavos)}</span>
                <span className="block text-xs text-texto-2">por mês</span>
              </span>
            </button>
          );
        })}
        {plano && (
          <p className="text-center text-sm text-texto-2">
            Sem período de teste. A assinatura renova automaticamente por {reais(plano.precoCentavos)} a cada{' '}
            {periodo(plano.meses)} até você cancelar.
          </p>
        )}
        <button
          type="button"
          className="w-full rounded-botao bg-primaria px-4 py-3 font-medium text-texto"
          onClick={() => {
            setCheckout(true);
            window.scrollTo({ top: 0 });
            requisitar('/app/oferta/eventos', 'POST', { tipo: 'assinar_clicado' }).catch(() => undefined);
          }}
        >
          Assinar
        </button>
      </section>

      <section className="space-y-3 rounded-cartao bg-white p-6">
        <h2 className="text-xl font-semibold">O que você recebe</h2>
        <ul className="space-y-2 text-texto-2">
          {BENEFICIOS.map((b) => (
            <li key={b}>
              <span aria-hidden className="mr-2 text-texto">✓</span>
              {b}
            </li>
          ))}
        </ul>
      </section>

      <section className="space-y-2 rounded-cartao bg-white p-6">
        <h2 className="text-xl font-semibold">Direito de arrependimento</h2>
        <p className="text-texto-2">
          Se mudar de ideia, você pode pedir o cancelamento em até 7 dias após o primeiro pagamento e recebe o valor
          integral de volta, sem precisar justificar.
        </p>
      </section>

      <section className="space-y-3 rounded-cartao bg-white p-6">
        <h2 className="text-xl font-semibold">Perguntas frequentes</h2>
        {PERGUNTAS.map((q) => (
          <details key={q.pergunta} className="rounded-botao bg-trilha p-3">
            <summary className="cursor-pointer font-medium">{q.pergunta}</summary>
            <p className="mt-2 text-texto-2">{q.resposta}</p>
          </details>
        ))}
      </section>

      <button type="button" className="w-full py-2 text-texto-2 underline" onClick={aoRefazer}>
        Refazer o quiz
      </button>
    </div>
  );
}
