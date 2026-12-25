import { useEffect, useState, type ReactNode } from 'react';
import { ApiError, requisitar } from './api';
import { Icone as IconeComum, ICONE_REFEICAO, TituloCartao } from './Icones';

interface ItemPlano {
  refeicao: string;
  nomeRefeicao: string;
  nomeReceita: string;
  porcao: number;
  kcal: number;
  proteina: number;
  carboidrato: number;
  gordura: number;
}

interface Registro {
  id: string;
  refeicao: string;
  descricao: string;
  kcal: number;
  origem: string;
}

interface Dia {
  data: string;
  hoje: string;
  metas?: { kcal: number; proteinaG: number; carboidratoG: number; gorduraG: number };
  refeicoesPlano: ItemPlano[];
  registros: Registro[];
  totais: { kcal: number; proteina: number; carboidrato: number; gordura: number };
  metricas: { aguaMl?: number; sonoHoras?: number; passos?: number };
}

interface Progresso {
  pontos: { data: string; pesoKg: number }[];
  pesoInicialKg?: number;
  metaKg?: number;
}

const COR_REFEICAO: Record<string, string> = {
  cafe: 'bg-primaria', lanche_manha: 'bg-secundaria', almoco: 'bg-secundaria', lanche: 'bg-secundaria',
  jantar: 'bg-destaque', outro: 'bg-superficie-alt'
};

const NOME_REFEICAO: Record<string, string> = {
  cafe: 'Café da manhã', lanche_manha: 'Lanche da manhã', almoco: 'Almoço', lanche: 'Lanche da tarde',
  jantar: 'Jantar', outro: 'Outro'
};

const SEMANA = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'];

function numero(n?: number, casas = 1) {
  if (n == null) return '—';
  return n.toLocaleString('pt-BR', { maximumFractionDigits: casas });
}

function somarDias(iso: string, dias: number) {
  const d = new Date(`${iso}T12:00:00`);
  d.setDate(d.getDate() + dias);
  return d.toISOString().slice(0, 10);
}

function Cartao({ titulo, icone, children, acao }: { titulo: string; icone?: ReactNode; children: ReactNode; acao?: ReactNode }) {
  return (
    <section className="rounded-cartao bg-white p-4 md:p-5">
      <div className="mb-3 flex items-start justify-between gap-2">
        <h3 className="font-medium">{titulo}</h3>
        {icone && <span className="flex h-8 w-8 items-center justify-center rounded-botao bg-trilha text-texto-2">{icone}</span>}
        {acao}
      </div>
      {children}
    </section>
  );
}

// Medidor em arco: do peso inicial até a meta.
function Medidor({ inicial, atual, meta }: { inicial: number; atual: number; meta: number }) {
  const total = Math.abs(inicial - meta) || 1;
  const feito = Math.min(1, Math.max(0, Math.abs(inicial - atual) / total));
  const r = 80, cx = 100, cy = 100, comprimento = Math.PI * r;
  const arco = `M ${cx - r} ${cy} A ${r} ${r} 0 0 1 ${cx + r} ${cy}`;
  return (
    <svg viewBox="0 0 200 115" className="mx-auto w-full max-w-[260px]" aria-hidden>
      <path d={arco} fill="none" stroke="#FFE6B5" strokeWidth={22} strokeLinecap="round" />
      <path d={arco} fill="none" stroke="#FFA157" strokeWidth={22} strokeLinecap="round"
        strokeDasharray={`${comprimento * feito} ${comprimento}`} />
    </svg>
  );
}

// Anel de calorias restantes.
function Anel({ consumido, meta }: { consumido: number; meta: number }) {
  const r = 70, c = 2 * Math.PI * r;
  const fracao = meta > 0 ? Math.min(1, consumido / meta) : 0;
  return (
    <svg viewBox="0 0 180 180" className="h-44 w-44 -rotate-90" aria-hidden>
      <circle cx="90" cy="90" r={r} fill="none" stroke="#F6F6F8" strokeWidth={16} />
      <circle cx="90" cy="90" r={r} fill="none" stroke="#FFA157" strokeWidth={16} strokeLinecap="round"
        strokeDasharray={c} strokeDashoffset={c * (1 - fracao)} />
    </svg>
  );
}

function BarraMacro({ rotulo, valor, meta, cor }: { rotulo: string; valor: number; meta?: number; cor: string }) {
  const pct = meta ? Math.round((valor / meta) * 100) : 0;
  return (
    <div className="flex items-center gap-3 rounded-botao bg-trilha p-3">
      <div className="w-24 shrink-0">
        <span className="text-xl font-semibold">{valor}</span>
        <span className="text-xs text-texto-2"> /{meta ? Math.round(meta) : '—'} g</span>
      </div>
      <div className="min-w-0 flex-1">
        <div className="flex justify-between text-xs text-texto-2"><span>{rotulo}</span><span>{pct}%</span></div>
        <div className="mt-1 h-2 rounded-full bg-white">
          <div className={`h-full rounded-full ${cor}`} style={{ width: `${Math.min(100, pct)}%` }} />
        </div>
      </div>
    </div>
  );
}

// Painel inicial do assinante (layout de 3 colunas). Apenas dados reais do Vivaleve.
export default function Painel({ nome, irPara }: { nome?: string | null; irPara: (aba: string) => void }) {
  const [hoje, setHoje] = useState<Dia | null>(null);
  const [selecionado, setSelecionado] = useState<Dia | null>(null);
  const [progresso, setProgresso] = useState<Progresso | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    requisitar<Dia>('/app/diario').then((d) => {
      setHoje(d);
      setSelecionado(d);
    }).catch((ex) => setErro(ex instanceof ApiError ? ex.message : 'Não foi possível carregar o painel'));
    requisitar<Progresso>('/app/progresso').then(setProgresso).catch(() => undefined);
  }, []);

  async function selecionar(data: string) {
    try {
      setSelecionado(await requisitar<Dia>(`/app/diario?data=${data}`));
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível carregar o dia');
    }
  }

  async function marcar(item: ItemPlano) {
    if (!selecionado) return;
    try {
      const d = await requisitar<Dia>('/app/diario/refeicoes', 'POST', {
        data: selecionado.data, refeicao: item.refeicao, origem: 'plano'
      });
      setSelecionado(d);
      if (d.data === hoje?.data) setHoje(d);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível registrar');
    }
  }

  if (!hoje) return <p className="rounded-cartao bg-white p-6 text-texto-2">{erro || 'Carregando…'}</p>;

  const pesoAtual = progresso?.pontos.at(-1)?.pesoKg ?? progresso?.pesoInicialKg;
  const inicial = progresso?.pesoInicialKg;
  const meta = progresso?.metaKg;
  const faltam = pesoAtual != null && meta != null ? Math.abs(Math.round((pesoAtual - meta) * 10) / 10) : null;
  const metaAguaMl = pesoAtual ? Math.round(pesoAtual * 35 / 50) * 50 : undefined; // regra proposta: 35 ml/kg
  const agua = hoje.metricas.aguaMl ?? 0;
  const kcalMeta = hoje.metas?.kcal ?? 0;
  const restante = Math.max(0, Math.round(kcalMeta - hoje.totais.kcal));
  const registradas = new Set((selecionado?.registros ?? []).map((r) => r.refeicao));

  // Semana (domingo a sábado) que contém o dia de hoje.
  const dataHoje = new Date(`${hoje.hoje}T12:00:00`);
  const domingo = somarDias(hoje.hoje, -dataHoje.getDay());
  const dias = Array.from({ length: 7 }, (_, i) => somarDias(domingo, i));
  const mesAno = dataHoje.toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' });

  return (
    <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_320px]">
      <div className="min-w-0 space-y-6">
        <div className="hidden md:block">
          <h1 className="text-2xl font-semibold">Olá{nome ? `, ${nome}` : ''}! 👋</h1>
          <p className="text-texto-2">Vamos seguir juntos rumo a uma rotina mais saudável.</p>
        </div>

        {erro && <p className="rounded-botao bg-destaque-suave p-3 text-sm">{erro}</p>}

        <div className="grid grid-cols-2 gap-3 md:gap-4 2xl:grid-cols-4">
          <Cartao titulo="Peso" icone={<IconeComum nome="balanca" />}>
            <p className="text-2xl font-semibold">{numero(pesoAtual)} <span className="text-sm font-normal text-texto-2">kg</span></p>
            <p className="mt-1 text-sm text-texto-2">meta {numero(meta)} kg</p>
          </Cartao>
          <Cartao titulo="Passos" icone={<IconeComum nome="passos" />}>
            <p className="text-2xl font-semibold">{hoje.metricas.passos != null ? numero(hoje.metricas.passos, 0) : '—'} <span className="text-sm font-normal text-texto-2">passos</span></p>
            <button type="button" onClick={() => irPara('diario')} className="mt-1 text-sm text-texto-2 underline">Registrar no diário</button>
          </Cartao>
          <Cartao titulo="Sono" icone={<IconeComum nome="lua" />}>
            <p className="text-2xl font-semibold">{hoje.metricas.sonoHoras != null ? numero(hoje.metricas.sonoHoras) : '—'} <span className="text-sm font-normal text-texto-2">horas</span></p>
            <button type="button" onClick={() => irPara('diario')} className="mt-1 text-sm text-texto-2 underline">Registrar no diário</button>
          </Cartao>
          <Cartao titulo="Água" icone={<IconeComum nome="gota" />}>
            <p className="text-2xl font-semibold">{numero(agua / 1000)} <span className="text-sm font-normal text-texto-2">de {numero((metaAguaMl ?? 0) / 1000)} litros</span></p>
            <div className="mt-2 h-8 overflow-hidden rounded-botao bg-trilha">
              <div className="h-full bg-secundaria" style={{ width: `${metaAguaMl ? Math.min(100, (agua / metaAguaMl) * 100) : 0}%` }} />
            </div>
          </Cartao>
        </div>

        <div className="grid gap-4 lg:grid-cols-[minmax(0,2fr)_minmax(0,3fr)]">
          <Cartao titulo="Seu peso" icone={<IconeComum nome="balanca" />}>
            {inicial != null && meta != null && pesoAtual != null ? (
              <>
                <div className="relative">
                  <Medidor inicial={inicial} atual={pesoAtual} meta={meta} />
                  <div className="absolute inset-x-0 bottom-0 text-center">
                    <p className="text-3xl font-semibold">{numero(pesoAtual)} <span className="text-lg font-normal">kg</span></p>
                    <p className="text-xs text-texto-2">peso atual</p>
                  </div>
                </div>
                <div className="mt-2 flex justify-between text-sm">
                  <span className="text-texto-2">início <strong className="text-texto">{numero(inicial)}</strong></span>
                  <span className="text-texto-2">{faltam != null ? `${numero(faltam)} kg para a meta` : ''}</span>
                  <span className="text-texto-2">meta <strong className="text-texto">{numero(meta)}</strong></span>
                </div>
                <p className="mt-4 border-t border-primaria pt-4 text-center text-sm text-texto-2">
                  Cada pequeno passo conta. Siga no seu ritmo.
                </p>
              </>
            ) : (
              <p className="text-sm text-texto-2">Registre seu peso em Progresso para acompanhar aqui.</p>
            )}
          </Cartao>

          <Cartao titulo="Calorias de hoje" icone={<IconeComum nome="fogo" />}>
            <div className="flex flex-col items-center gap-5 sm:flex-row">
              <div className="relative shrink-0">
                <Anel consumido={hoje.totais.kcal} meta={kcalMeta} />
                <div className="absolute inset-0 flex flex-col items-center justify-center">
                  <IconeComum nome="fogo" className="h-5 w-5 text-texto-3" />
                  <p className="text-2xl font-semibold">{numero(restante, 0)} <span className="text-sm font-normal">kcal</span></p>
                  <p className="text-xs text-texto-2">restantes</p>
                </div>
              </div>
              <div className="w-full min-w-0 space-y-3">
                <div className="flex items-center gap-3">
                  <span className="flex h-9 w-9 items-center justify-center rounded-full bg-trilha text-texto-2"><IconeComum nome="talheres" /></span>
                  <div>
                    <p className="text-lg font-semibold">{numero(hoje.totais.kcal, 0)} kcal</p>
                    <p className="text-xs text-texto-2">consumidas de {numero(kcalMeta, 0)}</p>
                  </div>
                </div>
                <BarraMacro rotulo="Carboidratos" valor={hoje.totais.carboidrato} meta={hoje.metas?.carboidratoG} cor="bg-primaria" />
                <BarraMacro rotulo="Proteínas" valor={hoje.totais.proteina} meta={hoje.metas?.proteinaG} cor="bg-secundaria" />
                <BarraMacro rotulo="Gorduras" valor={hoje.totais.gordura} meta={hoje.metas?.gorduraG} cor="bg-destaque" />
              </div>
            </div>
          </Cartao>
        </div>

        <section className="rounded-cartao bg-white p-5">
          <div className="mb-3 flex items-center justify-between">
            <TituloCartao icone="talheres" className="text-base">Refeições de hoje no seu plano</TituloCartao>
            <button type="button" onClick={() => irPara('plano')} className="text-sm text-texto-2 underline">Ver plano completo</button>
          </div>
          <div className="grid gap-3 md:grid-cols-2">
            {hoje.refeicoesPlano.map((it) => (
              <div key={it.refeicao} className="rounded-botao border border-trilha p-4">
                <div className="mb-2 flex flex-wrap gap-2 text-xs">
                  <span className={`inline-flex items-center gap-1 rounded-etiqueta px-2 py-0.5 font-medium ${COR_REFEICAO[it.refeicao] ?? 'bg-trilha'}`}><IconeComum nome={ICONE_REFEICAO[it.refeicao] ?? 'talheres'} className="h-3.5 w-3.5" />{it.nomeRefeicao}</span>
                  <span className="rounded-etiqueta bg-trilha px-2 py-0.5">{it.kcal} kcal</span>
                </div>
                <p className="font-medium">{it.nomeReceita}</p>
                <div className="mt-2 flex gap-2 text-xs">
                  <span className="rounded-etiqueta bg-primaria-suave px-2 py-0.5">C {it.carboidrato} g</span>
                  <span className="rounded-etiqueta bg-secundaria-suave px-2 py-0.5">P {it.proteina} g</span>
                  <span className="rounded-etiqueta bg-destaque-suave px-2 py-0.5">G {it.gordura} g</span>
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>

      <aside className="space-y-6">
        <section className="rounded-cartao bg-white p-5">
          <p className="mb-3 flex items-center gap-2 font-medium capitalize"><IconeComum nome="calendario" className="h-4 w-4 text-texto-2" />{mesAno}</p>
          <div className="grid grid-cols-7 gap-1 text-center">
            {dias.map((d) => {
              const data = new Date(`${d}T12:00:00`);
              const ativo = d === selecionado?.data;
              const futuro = d > hoje.hoje;
              return (
                <button key={d} type="button" disabled={futuro} onClick={() => selecionar(d)}
                  className={`rounded-botao py-2 text-xs ${ativo ? 'bg-primaria font-semibold' : 'hover:bg-trilha'} disabled:opacity-30`}>
                  <span className="block text-texto-2">{SEMANA[data.getDay()]}</span>
                  <span className="block text-lg">{data.getDate()}</span>
                </button>
              );
            })}
          </div>
        </section>

        <section className="space-y-3">
          {(selecionado?.refeicoesPlano ?? []).map((it) => {
            const feito = registradas.has(it.refeicao);
            return (
              <div key={it.refeicao} className="rounded-cartao bg-white p-4">
                <div className="mb-2 flex items-center gap-2 text-xs">
                  <button type="button" onClick={() => !feito && marcar(it)} aria-label={feito ? 'Registrada' : 'Marcar como comida'}
                    aria-pressed={feito}
                    className={`flex h-6 w-6 items-center justify-center rounded-etiqueta border-2 ${feito ? 'border-primaria bg-primaria' : 'border-superficie-alt bg-white'}`}>
                    {feito && <span className="text-xs font-bold">✓</span>}
                  </button>
                  <span className={`inline-flex items-center gap-1 rounded-etiqueta px-2 py-0.5 font-medium ${COR_REFEICAO[it.refeicao] ?? 'bg-trilha'}`}><IconeComum nome={ICONE_REFEICAO[it.refeicao] ?? 'talheres'} className="h-3.5 w-3.5" />{it.nomeRefeicao}</span>
                  <span className="rounded-etiqueta bg-trilha px-2 py-0.5">{it.kcal} kcal</span>
                </div>
                <p className="text-sm font-medium">{it.nomeReceita}</p>
                <p className="mt-1 text-xs text-texto-2">C {it.carboidrato} g · P {it.proteina} g · G {it.gordura} g</p>
              </div>
            );
          })}
        </section>

        <section className="rounded-cartao bg-white p-5">
          <div className="mb-3"><TituloCartao icone="atividade" cor="bg-secundaria" className="text-base">Atividade do dia</TituloCartao></div>
          {(selecionado?.registros ?? []).length === 0 ? (
            <p className="text-sm text-texto-2">Nada registrado ainda neste dia.</p>
          ) : (
            <ol className="space-y-4 border-l-2 border-trilha pl-4">
              {selecionado!.registros.map((r) => (
                <li key={r.id} className="relative text-sm">
                  <span className={`absolute -left-[25px] top-1 h-3 w-3 rounded-full ${COR_REFEICAO[r.refeicao] ?? 'bg-primaria'}`} />
                  <p className="font-medium">{NOME_REFEICAO[r.refeicao] ?? 'Refeição'} registrado</p>
                  <p className="text-texto-2">{r.descricao} ({r.kcal} kcal)</p>
                </li>
              ))}
            </ol>
          )}
        </section>
      </aside>
    </div>
  );
}
