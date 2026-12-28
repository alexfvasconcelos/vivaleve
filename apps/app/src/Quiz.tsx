import { useEffect, useState, type FormEvent, type ReactNode } from 'react';
import { ApiError, requisitar } from './api';
import Oferta from './Oferta';

interface Opcao {
  codigo: string;
  texto: string;
  exclusiva: boolean;
}

interface Pergunta {
  codigo: string;
  bloco: string;
  texto: string;
  ajuda: string | null;
  tipo: 'unica' | 'multipla' | 'escala' | 'numero' | 'data';
  obrigatoria: boolean;
  dadoSaude: boolean;
  minimo: number | null;
  maximo: number | null;
  unidade: string | null;
  opcoes: Opcao[];
}

interface Estrutura {
  perguntas: Pergunta[];
}

interface EstadoQuiz {
  sessaoPublicId?: string;
  estado: string;
  proxima: string;
  respostas: Record<string, unknown>;
  imc?: number;
  leadRegistrado?: boolean;
}

interface ConsentimentoTexto {
  titulo: string;
  conteudo: string;
}

const botao = 'quiz-acao w-full rounded-botao px-4 py-3 font-semibold transition disabled:cursor-not-allowed';
const cartao = 'quiz-opcao w-full rounded-botao border px-4 py-3 text-left transition';

// Quiz público (06 §9): sem login; o backend decide a próxima etapa e valida cada resposta.
export default function Quiz() {
  const [estrutura, setEstrutura] = useState<Estrutura | null>(null);
  const [estado, setEstado] = useState<EstadoQuiz | null>(null);
  const [menor, setMenor] = useState(false);
  const [erro, setErro] = useState('');
  const [incentivosVistos, setIncentivosVistos] = useState<string[]>([]);

  useEffect(() => {
    (async () => {
      try {
        setEstrutura(await requisitar<Estrutura>('/app/quiz/atual'));
        try {
          setEstado(await requisitar<EstadoQuiz>('/app/quiz/sessoes/atual'));
        } catch (ex) {
          if (ex instanceof ApiError && ex.status === 404) {
            setEstado(await requisitar<EstadoQuiz>('/app/quiz/sessoes', 'POST'));
          } else {
            throw ex;
          }
        }
      } catch (ex) {
        setErro(ex instanceof ApiError ? ex.message : 'Nao foi possivel carregar o quiz');
      }
    })();
  }, []);

  async function enviar<T>(acao: () => Promise<T>) {
    setErro('');
    try {
      return await acao();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao enviar');
      return undefined;
    }
  }

  async function responder(codigo: string, valor: unknown) {
    const r = await enviar(() =>
      requisitar<EstadoQuiz>(`/app/quiz/sessoes/atual/respostas/${codigo}`, 'PUT', { valor })
    );
    if (r?.estado === 'encerrado_menor_idade') {
      setMenor(true);
    } else if (r) {
      setEstado(r);
    }
    return Boolean(r);
  }

  async function recomecar() {
    setMenor(false);
    const r = await enviar(() => requisitar<EstadoQuiz>('/app/quiz/sessoes', 'POST'));
    if (r) setEstado(r);
  }

  const perguntas = estrutura?.perguntas ?? [];
  const atual = perguntas.find((p) => p.codigo === estado?.proxima);
  const indice = atual ? perguntas.indexOf(atual) : perguntas.length;
  const progresso = perguntas.length ? Math.round((indice / perguntas.length) * 100) : 0;
  const respostas = estado?.respostas ?? {};
  const incentivo = atual && !incentivosVistos.includes(atual.codigo) ? textoIncentivo(atual.codigo, respostas) : null;
  // Altura e peso atual na mesma tela, quando o peso é a próxima pergunta.
  const pesoJunto = atual?.codigo === 'altura' ? perguntas.find((p) => p.codigo === 'peso_atual') : undefined;
  const etapaNavegacao = menor ? null : estado?.estado === 'concluida' ? 'oferta'
    : estado?.estado === 'em_andamento' ? (incentivo ? `incentivo:${atual?.codigo}` : estado.proxima) : null;

  // Somente etapa e tipo de interação; nunca envia o valor escolhido ou digitado.
  function registrarNavegacao(tipo: 'visualizacao' | 'clique', etapa = etapaNavegacao) {
    if (etapa) void requisitar('/app/quiz/sessoes/atual/navegacao', 'POST', { etapa, tipo }).catch(() => {});
  }

  useEffect(() => {
    if (!etapaNavegacao || !estrutura) return;
    void requisitar('/app/quiz/sessoes/atual/navegacao', 'POST', {
      etapa: etapaNavegacao, tipo: 'visualizacao'
    }).catch(() => {});
  }, [etapaNavegacao, estrutura, estado?.estado, estado?.sessaoPublicId]);

  return (
    <main className="quiz-layout min-h-screen px-4 py-8 text-texto">
      <div className="mx-auto max-w-md space-y-6" onClickCapture={(evento) => {
        if ((evento.target as HTMLElement).closest('button, input, a')) registrarNavegacao('clique');
      }}>
        <header className="space-y-3">
          {/* Quem já assina chega pelo mesmo link da campanha: "Entrar" fica visível no topo. */}
          <div className="flex items-center justify-between">
            <h1 className="quiz-marca text-2xl font-semibold">Vivaleve<span aria-hidden="true">.</span></h1>
            <a className="quiz-entrar rounded-botao border-2 px-4 py-1.5 text-sm font-semibold" href="/entrar">
              Entrar
            </a>
          </div>
          {estado?.estado === 'em_andamento' && !menor && (
            <div className="quiz-trilha h-2 w-full overflow-hidden rounded-full" role="progressbar" aria-label="Progresso do quiz" aria-valuenow={progresso} aria-valuemin={0} aria-valuemax={100}>
              <div
                className="quiz-progresso h-full transition-all"
                style={{ width: `${progresso}%` }}
              />
            </div>
          )}
        </header>

        {erro && <p className="rounded-botao bg-destaque-suave p-3 text-sm text-texto">{erro}</p>}

        {menor ? (
          <Mensagem titulo="Obrigado pelo interesse!">
            O Vivaleve é destinado a pessoas com 18 anos ou mais. Por isso, não podemos continuar. Nenhuma das suas
            respostas foi guardada.
            <button type="button" className={`${botao} mt-6`} onClick={recomecar}>
              Voltar ao início
            </button>
          </Mensagem>
        ) : !estado || !estrutura ? (
          !erro && <p className="text-center">Carregando…</p>
        ) : estado.estado === 'encerrada_sem_consentimento' ? (
          <Mensagem titulo="Tudo bem">
            Sem o consentimento para dados de saúde não conseguimos montar seu plano. As respostas que você deu foram
            apagadas.
            <button type="button" className={`${botao} mt-6`} onClick={recomecar}>
              Recomeçar o quiz
            </button>
          </Mensagem>
        ) : estado.estado === 'concluida' ? (
          <Compilando>
            <Oferta respostas={estado.respostas} imc={estado.imc} aoRefazer={recomecar} />
          </Compilando>
        ) : estado.proxima === 'consentimento_saude' ? (
          <ConsentimentoSaude
            aoResponder={async (aceito) => {
              const r = await enviar(() =>
                requisitar<EstadoQuiz>('/app/quiz/sessoes/atual/consentimento-saude', 'POST', { aceito })
              );
              if (r) setEstado(r);
            }}
          />
        ) : estado.proxima === 'email' ? (
          <Email
            imc={estado.imc}
            leadRegistrado={Boolean(estado.leadRegistrado)}
            aoEnviar={async (email, aceitaMarketing) => {
              const r = await enviar(async () => {
                await requisitar('/app/quiz/sessoes/atual/email', 'POST', { email, aceitaMarketing });
                return requisitar<EstadoQuiz>('/app/quiz/sessoes/atual/concluir', 'POST');
              });
              if (r) setEstado(r);
            }}
          />
        ) : atual && incentivo ? (
          <Incentivo texto={incentivo} aoContinuar={() => setIncentivosVistos((v) => [...v, atual.codigo])} />
        ) : atual && pesoJunto ? (
          <AlturaPeso
            altura={atual}
            peso={pesoJunto}
            valores={respostas}
            aoResponder={async (altura, peso) => {
              if (await responder(atual.codigo, altura)) await responder(pesoJunto.codigo, peso);
            }}
          />
        ) : atual ? (
          <PerguntaTela
            key={atual.codigo}
            pergunta={atual}
            valorInicial={estado.respostas[atual.codigo]}
            imc={estado.imc}
            aoResponder={(valor) => responder(atual.codigo, valor)}
          />
        ) : null}
      </div>
    </main>
  );
}

// Frases de incentivo entre os blocos, antes de certas perguntas (aparecem uma vez por visita).
function textoIncentivo(codigo: string, r: Record<string, unknown>): string | null {
  const objetivo = r.objetivo_geral ?? r.objetivo_academia;
  if (codigo === 'sexo_calculo') {
    switch (objetivo) {
      case 'perder_peso':
        return 'Ótimo objetivo! Vamos montar um plano para emagrecer comendo comida de verdade, sem passar fome.';
      case 'definir':
        return 'Boa escolha! Para definir, o plano prioriza proteína para preservar os músculos enquanto a gordura vai embora.';
      case 'ganhar_massa':
        return 'Ótimo! Ganhar massa e perder gordura ao mesmo tempo pede proteína certa em cada refeição, e é isso que vamos montar.';
      case 'ganhar_peso':
        return 'Combinado! Vamos montar um plano para ganhar peso de forma saudável, com refeições práticas e nutritivas.';
      default:
        return 'Combinado! Vamos montar uma alimentação equilibrada que caiba na sua rotina.';
    }
  }
  if (codigo === 'refeicoes_dia') {
    return 'Agora vamos falar da sua rotina na cozinha. O plano vai caber no seu tempo e no seu jeito de comer.';
  }
  if (codigo === 'altura') {
    const fome = Number(r.afirmacao_fome ?? 0);
    const dietas = Number(r.afirmacao_dietas ?? 0);
    if (fome >= 4) {
      return 'Isso é muito mais comum do que parece. Por isso o seu plano prioriza saciedade: proteína e fibra em todas as refeições.';
    }
    if (dietas >= 4) {
      return 'Dietas muito restritivas costumam não durar. O seu plano vai no seu ritmo, com acompanhamento a cada 3 semanas.';
    }
    return 'Falta pouco! Agora só algumas medidas para calcularmos suas calorias e proteínas.';
  }
  return null;
}

function Incentivo({ texto, aoContinuar }: { texto: string; aoContinuar: () => void }) {
  return (
    <section className="space-y-6 rounded-cartao bg-white p-6 text-center">
      <p className="text-lg leading-relaxed">{texto}</p>
      <button type="button" className={botao} onClick={aoContinuar}>
        Continuar
      </button>
    </section>
  );
}

function AlturaPeso({
  altura,
  peso,
  valores,
  aoResponder
}: {
  altura: Pergunta;
  peso: Pergunta;
  valores: Record<string, unknown>;
  aoResponder: (altura: number, peso: number) => void;
}) {
  const [a, setA] = useState(valores.altura == null ? '' : String(valores.altura));
  const [p, setP] = useState(valores.peso_atual == null ? '' : String(valores.peso_atual));
  const numero = (t: string) => Number(t.replace(',', '.'));
  const campo = (pergunta: Pergunta, valor: string, mudar: (v: string) => void) => (
    <label className="block space-y-1">
      <span className="text-sm font-medium text-texto-2">{pergunta.texto}</span>
      <span className="flex items-center gap-2 rounded-botao bg-white px-4">
        <input
          className="w-full bg-transparent py-3 outline-none"
          type="text"
          inputMode="decimal"
          value={valor}
          onChange={(e) => mudar(e.target.value)}
          placeholder={pergunta.minimo != null ? `${pergunta.minimo} a ${pergunta.maximo}` : undefined}
        />
        {pergunta.unidade && <span className="text-texto-2">{pergunta.unidade}</span>}
      </span>
    </label>
  );

  return (
    <form
      className="space-y-5"
      onSubmit={(e) => {
        e.preventDefault();
        aoResponder(numero(a), numero(p));
      }}
    >
      <p className="text-center text-sm font-medium text-texto-2">{altura.bloco}</p>
      <h2 className="text-center text-2xl font-semibold leading-snug">Sua altura e seu peso atual</h2>
      {campo(altura, a, setA)}
      {campo(peso, p, setP)}
      <button type="submit" className={botao} disabled={a === '' || p === ''}>
        Continuar
      </button>
    </form>
  );
}

const ETAPAS_COMPILACAO = [
  'Analisando suas respostas',
  'Considerando sua rotina e seu nível de atividade',
  'Respeitando suas preferências e restrições',
  'Organizando suas refeições do dia'
];

// Tela de transição ao concluir o quiz; ao chegar a 100% mostra o conteúdo final.
// Sem estatísticas ou depoimentos (06 §9.1).
function Compilando({ children }: { children: ReactNode }) {
  const [progresso, setProgresso] = useState(0);

  useEffect(() => {
    const id = window.setInterval(() => {
      setProgresso((p) => {
        if (p >= 100) {
          window.clearInterval(id);
          return 100;
        }
        return p + 1;
      });
    }, 60);
    return () => window.clearInterval(id);
  }, []);

  if (progresso >= 100) {
    return <>{children}</>;
  }

  const etapa = Math.min(ETAPAS_COMPILACAO.length - 1, Math.floor(progresso / (100 / ETAPAS_COMPILACAO.length)));
  const raio = 54;
  const circunferencia = 2 * Math.PI * raio;

  return (
    <section className="space-y-8 rounded-cartao bg-white p-6 text-center" aria-live="polite">
      <h2 className="text-2xl font-semibold leading-snug">Compilando seu plano alimentar personalizado</h2>
      <div className="relative mx-auto h-40 w-40">
        <svg viewBox="0 0 120 120" className="h-full w-full -rotate-90">
          <circle cx="60" cy="60" r={raio} fill="none" stroke="#F6F6F8" strokeWidth="10" />
          <circle
            cx="60"
            cy="60"
            r={raio}
            fill="none"
            stroke="#FFA157"
            strokeWidth="10"
            strokeLinecap="round"
            strokeDasharray={circunferencia}
            strokeDashoffset={circunferencia * (1 - progresso / 100)}
          />
        </svg>
        <span className="absolute inset-0 flex items-center justify-center text-2xl font-semibold">{progresso}%</span>
      </div>
      <ul className="space-y-2 text-left">
        {ETAPAS_COMPILACAO.map((texto, i) => (
          <li key={texto} className={i <= etapa ? 'text-texto' : 'text-texto-3'}>
            <span aria-hidden className="mr-2">{i < etapa ? '✓' : i === etapa ? '•' : '○'}</span>
            {texto}
          </li>
        ))}
      </ul>
    </section>
  );
}

function Mensagem({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <section className="rounded-cartao bg-white p-6 text-center">
      <h2 className="mb-3 text-xl font-semibold">{titulo}</h2>
      <div className="text-texto-2">{children}</div>
    </section>
  );
}

function PerguntaTela({
  pergunta,
  valorInicial,
  imc,
  aoResponder
}: {
  pergunta: Pergunta;
  valorInicial: unknown;
  imc?: number;
  aoResponder: (valor: unknown) => void;
}) {
  const [multipla, setMultipla] = useState<string[]>(Array.isArray(valorInicial) ? (valorInicial as string[]) : []);
  const [texto, setTexto] = useState(valorInicial == null ? '' : String(valorInicial));

  function alternar(opcao: Opcao) {
    setMultipla((atual) => {
      if (atual.includes(opcao.codigo)) return atual.filter((c) => c !== opcao.codigo);
      if (opcao.exclusiva) return [opcao.codigo];
      const exclusivas = pergunta.opcoes.filter((o) => o.exclusiva).map((o) => o.codigo);
      return [...atual.filter((c) => !exclusivas.includes(c)), opcao.codigo];
    });
  }

  function enviarCampo(evento: FormEvent) {
    evento.preventDefault();
    if (pergunta.tipo === 'data') {
      aoResponder(texto === '' ? null : texto);
    } else {
      aoResponder(Number(texto.replace(',', '.')));
    }
  }

  return (
    <section className="space-y-5">
      <p className="text-center text-sm font-medium text-texto-2">{pergunta.bloco}</p>
      <h2 className="text-center text-2xl font-semibold leading-snug">{pergunta.texto}</h2>
      {pergunta.ajuda && <p className="text-center text-texto-2">{pergunta.ajuda}</p>}

      {pergunta.tipo === 'unica' && (
        <div className="space-y-3">
          {pergunta.opcoes.map((o) => (
            <button
              key={o.codigo}
              type="button"
              onClick={() => aoResponder(o.codigo)}
              aria-pressed={valorInicial === o.codigo}
              className={`${cartao} flex items-center justify-between gap-4`}
            >
              <span>{o.texto}</span>
              <span className="quiz-indicador" aria-hidden="true">{valorInicial === o.codigo ? '✓' : '→'}</span>
            </button>
          ))}
        </div>
      )}

      {pergunta.tipo === 'multipla' && (
        <div className="space-y-3">
          {pergunta.opcoes.map((o) => (
            <button
              key={o.codigo}
              type="button"
              onClick={() => alternar(o)}
              aria-pressed={multipla.includes(o.codigo)}
              className={`${cartao} flex items-center justify-between gap-4`}
            >
              <span>{o.texto}</span>
              <span className="quiz-indicador" aria-hidden="true">{multipla.includes(o.codigo) ? '✓' : '+'}</span>
            </button>
          ))}
          <button type="button" className={botao} disabled={multipla.length === 0} onClick={() => aoResponder(multipla)}>
            Próximo passo
          </button>
        </div>
      )}

      {pergunta.tipo === 'escala' && (
        <div className="space-y-2">
          <div className="grid grid-cols-5 gap-2">
            {[1, 2, 3, 4, 5].map((n) => (
              <button
                key={n}
                type="button"
                onClick={() => aoResponder(n)}
                aria-pressed={valorInicial === n}
                className="quiz-opcao quiz-escala rounded-botao border py-4 text-lg"
              >
                {n}
              </button>
            ))}
          </div>
          <div className="flex justify-between text-sm text-texto-2">
            <span>Nada a ver comigo</span>
            <span>Tudo a ver comigo</span>
          </div>
        </div>
      )}

      {(pergunta.tipo === 'numero' || pergunta.tipo === 'data') && (
        <form onSubmit={enviarCampo} className="space-y-4">
          <div className="flex items-center gap-2 rounded-botao bg-white px-4">
            <input
              className="w-full bg-transparent py-3 outline-none"
              type={pergunta.tipo === 'data' ? 'date' : 'text'}
              inputMode={pergunta.tipo === 'numero' ? 'decimal' : undefined}
              value={texto}
              onChange={(e) => setTexto(e.target.value)}
              placeholder={pergunta.minimo != null ? `${pergunta.minimo} a ${pergunta.maximo}` : undefined}
              aria-label={pergunta.texto}
            />
            {pergunta.unidade && <span className="text-texto-2">{pergunta.unidade}</span>}
          </div>
          {pergunta.codigo === 'peso_desejado' && imc != null && (
            <p className="rounded-botao bg-white p-3 text-center text-sm text-texto-2">
              Seu IMC hoje é {String(imc).replace('.', ',')}. Ele é só um ponto de partida: vamos definir sua meta
              com calma e no seu ritmo.
            </p>
          )}
          <button type="submit" className={botao} disabled={pergunta.obrigatoria && texto === ''}>
            Continuar
          </button>
          {!pergunta.obrigatoria && (
            <button type="button" className="w-full py-2 text-texto-2" onClick={() => aoResponder(null)}>
              Pular esta pergunta
            </button>
          )}
        </form>
      )}
    </section>
  );
}

function ConsentimentoSaude({ aoResponder }: { aoResponder: (aceito: boolean) => void }) {
  const [texto, setTexto] = useState<ConsentimentoTexto | null>(null);
  const [marcado, setMarcado] = useState(false);

  useEffect(() => {
    requisitar<ConsentimentoTexto>('/app/consentimentos/versao-atual?codigo=dados_saude')
      .then(setTexto)
      .catch(() => setTexto({ titulo: 'Uso dos seus dados de saúde', conteudo: '' }));
  }, []);

  return (
    <section className="space-y-5 rounded-cartao bg-white p-6">
      <h2 className="text-xl font-semibold">{texto?.titulo ?? 'Uso dos seus dados de saúde'}</h2>
      <p className="whitespace-pre-line text-texto-2">{texto?.conteudo}</p>
      <label className="flex items-start gap-3">
        <input type="checkbox" className="mt-1" checked={marcado} onChange={(e) => setMarcado(e.target.checked)} />
        <span>Concordo com o uso dos meus dados de saúde para montar meu plano.</span>
      </label>
      <button type="button" className={botao} disabled={!marcado} onClick={() => aoResponder(true)}>
        Continuar
      </button>
      <button type="button" className="w-full py-2 text-texto-2" onClick={() => aoResponder(false)}>
        Não concordo
      </button>
    </section>
  );
}

// IMC explicado em linguagem simples, com a faixa da OMS e sem tom de julgamento.
function faixaImc(imc: number) {
  if (imc < 18.5) return 'abaixo da faixa considerada saudável (18,5 a 24,9)';
  if (imc < 25) return 'dentro da faixa considerada saudável (18,5 a 24,9)';
  if (imc < 30) return 'um pouco acima da faixa considerada saudável (18,5 a 24,9)';
  return 'acima da faixa considerada saudável (18,5 a 24,9)';
}

function ExplicacaoImc({ imc }: { imc: number }) {
  return (
    <div className="space-y-2 rounded-botao bg-white p-4 text-sm text-texto-2">
      <p className="text-center text-base text-texto">
        Seu IMC atual: <strong>{String(imc).replace('.', ',')}</strong>
      </p>
      <p>
        O IMC (Índice de Massa Corporal) é uma conta simples: seu peso dividido pela sua altura ao quadrado. É a
        referência usada pela Organização Mundial da Saúde para saber se o peso está adequado para a altura.
      </p>
      <p>
        O seu está {faixaImc(imc)}. Ele é só um ponto de partida: não mede músculos nem gordura, e o seu plano usa
        também idade, rotina e atividade física para calcular calorias e proteínas.
      </p>
    </div>
  );
}

function Email({
  imc,
  leadRegistrado,
  aoEnviar
}: {
  imc?: number;
  leadRegistrado: boolean;
  aoEnviar: (email: string, aceitaMarketing: boolean) => void;
}) {
  const [email, setEmail] = useState('');
  const [marketing, setMarketing] = useState(false);

  return (
    <form
      className="space-y-5"
      onSubmit={(e) => {
        e.preventDefault();
        aoEnviar(email, marketing);
      }}
    >
      <h2 className="text-center text-2xl font-semibold leading-snug">
        Digite seu e-mail para receber seu plano alimentar personalizado
      </h2>
      {imc != null && <ExplicacaoImc imc={imc} />}
      <input
        className="w-full rounded-botao bg-white px-4 py-3 outline-none"
        type="email"
        autoComplete="email"
        required
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        placeholder="seu@email.com"
        aria-label="E-mail"
      />
      <label className="flex items-start gap-3 text-sm text-texto-2">
        <input type="checkbox" className="mt-1" checked={marketing} onChange={(e) => setMarketing(e.target.checked)} />
        <span>Quero receber novidades e dicas do Vivaleve por e-mail (opcional).</span>
      </label>
      <button type="submit" className={botao}>
        {leadRegistrado ? 'Confirmar' : 'Enviar'}
      </button>
      <p className="text-center text-xs text-texto-2">
        Seus dados ficam protegidos e são apagados em 7 dias se você não contratar.
      </p>
    </form>
  );
}
