import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, requisitar } from './api';
import { Icone, ICONE_REFEICAO, TituloCartao } from './Icones';

interface ItemPlano {
  refeicao: string;
  nomeRefeicao: string;
  nomeReceita: string;
  porcao: number;
  kcal: number;
}

interface Registro {
  id: string;
  refeicao: string;
  descricao: string;
  quantidade: string;
  kcal: number;
  proteina: number;
  carboidrato: number;
  gordura: number;
  sentimento?: string;
  origem?: string;
  alimento?: number;
  gramas?: number;
}

interface DiaDiario {
  data: string;
  hoje: string;
  metas?: { kcal: number; proteinaG: number; carboidratoG: number; gorduraG: number };
  refeicoesPlano: ItemPlano[];
  registros: Registro[];
  totais: { kcal: number; proteina: number; carboidrato: number; gordura: number };
  metricas: { aguaMl?: number; sonoHoras?: number; passos?: number };
}

interface Alimento {
  codigo: number;
  descricao: string;
  kcal100g: number;
}

const NOME_REFEICAO: Record<string, string> = {
  cafe: 'Café da manhã', lanche_manha: 'Lanche da manhã', almoco: 'Almoço', lanche: 'Lanche da tarde',
  jantar: 'Jantar', outro: 'Outro'
};

// Sem opção de culpa: linguagem de acolhimento.
const SENTIMENTOS: Record<string, string> = {
  satisfeito: 'Satisfeito(a)', com_fome: 'Ainda com fome', cheio_demais: 'Cheio(a) demais', bem_disposto: 'Bem-disposto(a)'
};

const COR_REFEICAO_DIARIO: Record<string, string> = {
  cafe: 'bg-primaria', lanche_manha: 'bg-secundaria', almoco: 'bg-secundaria', lanche: 'bg-destaque', jantar: 'bg-superficie-alt'
};

function somarDias(iso: string, dias: number) {
  const d = new Date(`${iso}T12:00:00`);
  d.setDate(d.getDate() + dias);
  return d.toISOString().slice(0, 10);
}

function dataLonga(iso: string, hoje: string) {
  if (iso === hoje) return 'Hoje';
  if (iso === somarDias(hoje, -1)) return 'Ontem';
  return new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR', { weekday: 'long', day: '2-digit', month: '2-digit' });
}

// Diário alimentar e métricas do dia (CHG-022). Nutrição calculada no servidor.
export default function Diario() {
  const [dia, setDia] = useState<DiaDiario | null>(null);
  const [data, setData] = useState<string | null>(null);
  const [erro, setErro] = useState('');
  const [sentimento, setSentimento] = useState<Record<string, string>>({});
  const [busca, setBusca] = useState('');
  const [resultados, setResultados] = useState<Alimento[]>([]);
  const [escolhido, setEscolhido] = useState<Alimento | null>(null);
  const [gramas, setGramas] = useState('100');
  const [refeicaoAvulsa, setRefeicaoAvulsa] = useState('lanche');
  const [metricas, setMetricas] = useState({ aguaMl: '', sonoHoras: '', passos: '' });
  const [editando, setEditando] = useState<{ id: string; refeicao: string; sentimento: string; gramas: string } | null>(null);

  async function executar(acao: () => Promise<DiaDiario>) {
    setErro('');
    try {
      const r = await acao();
      setDia(r);
      setMetricas({
        aguaMl: r.metricas.aguaMl?.toString() ?? '',
        sonoHoras: r.metricas.sonoHoras?.toString() ?? '',
        passos: r.metricas.passos?.toString() ?? ''
      });
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível salvar');
    }
  }

  useEffect(() => {
    executar(() => requisitar<DiaDiario>(`/app/diario${data ? `?data=${data}` : ''}`));
  }, [data]);

  useEffect(() => {
    if (busca.trim().length < 2) {
      setResultados([]);
      return;
    }
    const id = window.setTimeout(() => {
      requisitar<Alimento[]>(`/app/alimentos?q=${encodeURIComponent(busca.trim())}`).then(setResultados).catch(() => undefined);
    }, 300);
    return () => window.clearTimeout(id);
  }, [busca]);

  if (!dia) return <p className="rounded-cartao bg-white p-6 text-texto-2">{erro || 'Carregando…'}</p>;

  const registradas = new Set(dia.registros.map((r) => r.refeicao));

  function registrarPlano(item: ItemPlano) {
    executar(() => requisitar<DiaDiario>('/app/diario/refeicoes', 'POST', {
      data: dia!.data, refeicao: item.refeicao, origem: 'plano', sentimento: sentimento[item.refeicao] || null
    }));
  }

  function registrarAvulso(evento: FormEvent) {
    evento.preventDefault();
    if (!escolhido) return;
    executar(() => requisitar<DiaDiario>('/app/diario/refeicoes', 'POST', {
      data: dia!.data, refeicao: refeicaoAvulsa, origem: 'alimento', alimento: escolhido.codigo,
      gramas: Number(gramas.replace(',', '.'))
    }));
    setEscolhido(null);
    setBusca('');
  }

  function salvarMetricas(evento: FormEvent) {
    evento.preventDefault();
    const num = (v: string) => (v.trim() === '' ? null : Number(v.replace(',', '.')));
    executar(() => requisitar<DiaDiario>('/app/diario/metricas', 'PUT', {
      data: dia!.data, aguaMl: num(metricas.aguaMl), sonoHoras: num(metricas.sonoHoras), passos: num(metricas.passos)
    }));
  }

  const barra = (valor: number, meta?: number) => (
    <div className="mt-1 h-2 rounded-full bg-trilha">
      <div className="h-full rounded-full bg-destaque" style={{ width: `${meta ? Math.min(100, (valor / meta) * 100) : 0}%` }} />
    </div>
  );

  return (
    <div className="space-y-4">
      <section className="space-y-4 rounded-cartao bg-white p-6">
        <div className="flex items-center justify-between gap-2">
          <button type="button" aria-label="Dia anterior" onClick={() => setData(somarDias(dia.data, -1))}
            className="rounded-botao px-3 py-2 text-xl hover:bg-trilha">‹</button>
          <h2 className="flex items-center gap-2 text-xl font-semibold capitalize"><Icone nome="calendario" className="h-5 w-5 text-texto-2" />{dataLonga(dia.data, dia.hoje)}</h2>
          <button type="button" aria-label="Próximo dia" disabled={dia.data >= dia.hoje}
            onClick={() => setData(somarDias(dia.data, 1))}
            className="rounded-botao px-3 py-2 text-xl hover:bg-trilha disabled:opacity-30">›</button>
        </div>
        <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          {([['Calorias', dia.totais.kcal, dia.metas?.kcal, 'kcal'], ['Proteína', dia.totais.proteina, dia.metas?.proteinaG, 'g'],
            ['Carboidrato', dia.totais.carboidrato, dia.metas?.carboidratoG, 'g'], ['Gordura', dia.totais.gordura, dia.metas?.gorduraG, 'g']] as const)
            .map(([rotulo, valor, meta, unidade]) => (
              <div key={rotulo}>
                <dt className="flex items-center gap-1 text-xs text-texto-2"><Icone nome={({ Calorias: 'fogo', Proteína: 'proteina', Carboidrato: 'carboidrato', Gordura: 'gordura' } as Record<string, string>)[rotulo]} className="h-3.5 w-3.5" />{rotulo}</dt>
                <dd className="font-semibold">{valor} <span className="text-sm font-normal text-texto-2">/ {meta ? Math.round(meta) : '—'} {unidade}</span></dd>
                {barra(valor, meta)}
              </div>
            ))}
        </dl>
      </section>

      {erro && <p className="rounded-botao bg-destaque-suave p-3 text-sm">{erro}</p>}

      <section className="space-y-4 rounded-cartao bg-white p-4 md:p-6">
        <div className="flex items-center justify-between gap-3">
          <TituloCartao icone="talheres" className="text-base">Refeições do seu plano</TituloCartao>
          {dia.refeicoesPlano.length > 0 && (
            <span className="rounded-etiqueta bg-trilha px-2.5 py-1 text-xs font-medium text-texto-2">
              {dia.refeicoesPlano.filter((it) => registradas.has(it.refeicao)).length} de {dia.refeicoesPlano.length} feitas
            </span>
          )}
        </div>
        {dia.refeicoesPlano.length > 0 && (
          <div className="flex gap-1.5">
            {dia.refeicoesPlano.map((it) => (
              <span key={it.refeicao} className={`h-1.5 flex-1 rounded-full ${registradas.has(it.refeicao) ? 'bg-primaria' : 'bg-trilha'}`} />
            ))}
          </div>
        )}
        {dia.refeicoesPlano.length === 0 && <p className="text-sm text-texto-2">Sem plano para este dia.</p>}
        <div className="grid items-start gap-3 sm:grid-cols-2">
          {dia.refeicoesPlano.map((item) => {
            const feita = registradas.has(item.refeicao);
            return (
              <div key={item.refeicao}
                className={`flex flex-col gap-3 rounded-cartao p-4 transition ${feita ? 'bg-primaria-suave/60' : 'bg-trilha'}`}>
                <div className="flex items-start gap-3">
                  <span className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-botao ${COR_REFEICAO_DIARIO[item.refeicao] ?? 'bg-white'}`}>
                    <Icone nome={ICONE_REFEICAO[item.refeicao] ?? 'talheres'} className="h-5 w-5 text-texto" />
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="text-xs text-texto-2">{item.nomeRefeicao}</p>
                    <p className="font-medium leading-snug">{item.nomeReceita}</p>
                    <p className="mt-0.5 flex items-center gap-1 text-xs text-texto-2"><Icone nome="fogo" className="h-3.5 w-3.5" />{item.kcal} kcal</p>
                  </div>
                  {feita && (
                    <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-primaria" title="Registrada">
                      <Icone nome="check" className="h-4 w-4" />
                    </span>
                  )}
                </div>
                {!feita && (
                  <>
                    <div className="flex flex-wrap gap-1.5" role="group" aria-label="Como você se sentiu? (opcional)">
                      {Object.entries(SENTIMENTOS).map(([v, t]) => {
                        const ativo = sentimento[item.refeicao] === v;
                        return (
                          <button key={v} type="button" aria-pressed={ativo}
                            onClick={() => setSentimento({ ...sentimento, [item.refeicao]: ativo ? '' : v })}
                            className={`rounded-full px-2.5 py-1 text-xs transition ${ativo ? 'bg-texto text-white' : 'bg-white text-texto-2 hover:bg-superficie-alt'}`}>
                            {t}
                          </button>
                        );
                      })}
                    </div>
                    <button type="button" onClick={() => registrarPlano(item)}
                      className="flex items-center justify-center gap-1.5 rounded-botao bg-primaria py-2.5 text-sm font-medium hover:brightness-95">
                      <Icone nome="check" className="h-4 w-4" />Comi esta refeição
                    </button>
                  </>
                )}
              </div>
            );
          })}
        </div>
      </section>

      <section className="space-y-3 rounded-cartao bg-white p-6">
        <TituloCartao icone="diario" cor="bg-secundaria" className="text-base">O que você registrou</TituloCartao>
        {dia.registros.length === 0 && <p className="text-sm text-texto-2">Nenhum registro neste dia.</p>}
        {dia.registros.map((r) => editando?.id === r.id ? (
          <div key={r.id} className="space-y-2 rounded-botao bg-trilha p-3 text-sm">
            <p className="font-medium">{r.descricao}</p>
            <div className="flex flex-wrap items-center gap-2">
              {r.origem === 'alimento' && r.alimento != null && (
                <label className="flex items-center gap-1">
                  <input value={editando.gramas} onChange={(e) => setEditando({ ...editando, gramas: e.target.value })} inputMode="decimal"
                    aria-label="Quantidade em gramas" className="w-20 rounded-botao border border-superficie-alt bg-white px-2 py-1" /> g
                </label>
              )}
              <select value={editando.refeicao} onChange={(e) => setEditando({ ...editando, refeicao: e.target.value })}
                aria-label="Refeição" className="rounded-botao border border-superficie-alt bg-white px-2 py-1">
                {Object.entries(NOME_REFEICAO).map(([v, t]) => <option key={v} value={v}>{t}</option>)}
              </select>
              <select value={editando.sentimento} onChange={(e) => setEditando({ ...editando, sentimento: e.target.value })}
                aria-label="Como se sentiu" className="rounded-botao border border-superficie-alt bg-white px-2 py-1">
                <option value="">Sem sentimento</option>
                {Object.entries(SENTIMENTOS).map(([v, t]) => <option key={v} value={v}>{t}</option>)}
              </select>
              <button type="button" className="rounded-botao bg-primaria px-3 py-1 font-medium" onClick={() => {
                const corpo: Record<string, unknown> = { refeicao: editando.refeicao, sentimento: editando.sentimento };
                if (r.origem === 'alimento' && r.alimento != null) corpo.gramas = Number(editando.gramas.replace(',', '.'));
                executar(() => requisitar<DiaDiario>(`/app/diario/registros/${r.id}`, 'PUT', corpo));
                setEditando(null);
              }}>Salvar</button>
              <button type="button" className="text-texto-2 underline" onClick={() => setEditando(null)}>Cancelar</button>
            </div>
          </div>
        ) : (
          <div key={r.id} className="flex items-start justify-between gap-3 text-sm">
            <div>
              <p className="font-medium">{r.descricao}</p>
              <p className="text-texto-2">
                {NOME_REFEICAO[r.refeicao]} · {r.quantidade} · {r.kcal} kcal
                {r.sentimento ? ` · ${SENTIMENTOS[r.sentimento]}` : ''}
              </p>
            </div>
            <span className="flex shrink-0 gap-3">
              <button type="button" className="text-texto-2 underline" onClick={() => setEditando({
                id: r.id, refeicao: r.refeicao, sentimento: r.sentimento ?? '', gramas: String(r.gramas ?? '')
              })}><span className="inline-flex items-center gap-1"><Icone nome="lapis" className="h-4 w-4" />Editar</span></button>
              <button type="button" onClick={() => {
                if (window.confirm(`Remover "${r.descricao}"?`)) executar(() => requisitar<DiaDiario>(`/app/diario/registros/${r.id}`, 'DELETE'));
              }} className="text-texto-2 underline"><span className="inline-flex items-center gap-1"><Icone nome="lixeira" className="h-4 w-4" />Remover</span></button>
            </span>
          </div>
        ))}

        <form onSubmit={registrarAvulso} className="space-y-2 border-t border-trilha pt-4">
          <p className="flex items-center gap-1 text-sm font-medium"><Icone nome="mais" className="h-4 w-4" />Comeu outra coisa?</p>
          {!escolhido ? (
            <>
              <input value={busca} onChange={(e) => setBusca(e.target.value)} placeholder="Buscar alimento (ex.: banana, arroz)"
                className="w-full rounded-botao border border-superficie-alt px-4 py-2" />
              {resultados.length > 0 && (
                <ul className="max-h-56 overflow-y-auto rounded-botao border border-trilha">
                  {resultados.map((a) => (
                    <li key={a.codigo}>
                      <button type="button" onClick={() => setEscolhido(a)}
                        className="flex w-full justify-between gap-2 px-3 py-2 text-left text-sm hover:bg-trilha">
                        <span>{a.descricao}</span><span className="shrink-0 text-texto-2">{a.kcal100g} kcal/100 g</span>
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </>
          ) : (
            <div className="flex flex-wrap items-center gap-2 text-sm">
              <span className="font-medium">{escolhido.descricao}</span>
              <input value={gramas} onChange={(e) => setGramas(e.target.value)} inputMode="decimal" aria-label="Quantidade em gramas"
                className="w-24 rounded-botao border border-superficie-alt px-3 py-2" />
              <span>g em</span>
              <select value={refeicaoAvulsa} onChange={(e) => setRefeicaoAvulsa(e.target.value)}
                className="rounded-botao border border-superficie-alt bg-white px-2 py-2">
                {Object.entries(NOME_REFEICAO).map(([v, t]) => <option key={v} value={v}>{t}</option>)}
              </select>
              <button type="submit" className="rounded-botao bg-primaria px-3 py-2 font-medium">Registrar</button>
              <button type="button" onClick={() => setEscolhido(null)} className="text-texto-2 underline">Cancelar</button>
            </div>
          )}
        </form>
      </section>

      <form onSubmit={salvarMetricas} className="space-y-3 rounded-cartao bg-white p-6">
        <TituloCartao icone="gota" cor="bg-primaria-suave" className="text-base">Água, sono e passos</TituloCartao>
        <div className="grid gap-3 sm:grid-cols-3">
          <label className="text-sm"><span className="flex items-center gap-1"><Icone nome="gota" className="h-4 w-4" />Água (ml)</span>
            <input value={metricas.aguaMl} onChange={(e) => setMetricas({ ...metricas, aguaMl: e.target.value })} inputMode="numeric"
              className="mt-1 w-full rounded-botao border border-superficie-alt px-3 py-2" />
            <span className="mt-1 flex gap-1">
              {[250, 500].map((ml) => (
                <button key={ml} type="button" className="rounded-etiqueta bg-trilha px-2 py-1 text-xs"
                  onClick={() => setMetricas({ ...metricas, aguaMl: String((Number(metricas.aguaMl) || 0) + ml) })}>+{ml}</button>
              ))}
            </span>
          </label>
          <label className="text-sm"><span className="flex items-center gap-1"><Icone nome="lua" className="h-4 w-4" />Sono (horas)</span>
            <input value={metricas.sonoHoras} onChange={(e) => setMetricas({ ...metricas, sonoHoras: e.target.value })} inputMode="decimal"
              className="mt-1 w-full rounded-botao border border-superficie-alt px-3 py-2" />
          </label>
          <label className="text-sm"><span className="flex items-center gap-1"><Icone nome="passos" className="h-4 w-4" />Passos</span>
            <input value={metricas.passos} onChange={(e) => setMetricas({ ...metricas, passos: e.target.value })} inputMode="numeric"
              className="mt-1 w-full rounded-botao border border-superficie-alt px-3 py-2" />
          </label>
        </div>
        <button type="submit" className="rounded-botao bg-primaria px-4 py-2 font-medium">Salvar</button>
      </form>
    </div>
  );
}
