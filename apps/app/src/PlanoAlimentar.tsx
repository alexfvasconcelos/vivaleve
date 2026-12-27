import { Fragment, useEffect, useMemo, useState } from 'react';
import { ApiError, requisitar } from './api';
import { Icone, ICONE_REFEICAO, TituloCartao } from './Icones';

interface Ingrediente {
  alimento: string;
  grupo: string;
  gramas: number;
  unidade?: 'g' | 'ml';
  medida: string;
}

interface Item {
  refeicao: string;
  nomeRefeicao: string;
  receita: string;
  nomeReceita: string;
  porcao: number;
  totalG?: number;
  kcal: number;
  proteina: number;
  gordura: number;
  carboidrato: number;
  fibra: number;
  tempoMin: number;
  modoPreparo: string;
  ingredientes: Ingrediente[];
}

interface Dia {
  dia: number;
  data: string;
  kcal: number;
  proteina: number;
  gordura: number;
  carboidrato: number;
  fibra: number;
  sodio: number;
  itens: Item[];
}

interface Plano {
  estado: 'ativo' | 'revisao_necessaria';
  geradoEm: string;
  aviso: string;
  metas: { kcal: number; proteinaG: number; gorduraG: number; carboidratoG: number; estrategia: string };
  observacoes: string[];
  revisar?: boolean;
  validacao: { aprovado: boolean; erros: string[]; alertas: string[] };
  dias: Dia[];
  inicio: string;
  fimPlano: string;
  totalSemanas: number;
  semanaCorrente: number;
  semanaExibida: number;
  inicioSemana: string;
  fimSemana: string;
  hoje: string;
  proxima?: { semana: number; inicio: string; fim: string };
}

interface Alternativa {
  receita: string;
  nomeReceita: string;
  porcao: number;
  kcal: number;
  proteina: number;
  carboidrato: number;
  gordura: number;
  tempoMin: number;
}

interface Compras {
  semana: { grupo: string; itens: { alimento: string; gramas: number }[] }[];
}

const ESTRATEGIA: Record<string, string> = {
  perda: 'Objetivo: perder peso', definicao: 'Objetivo: definição', recomposicao: 'Objetivo: ganhar massa mantendo o peso',
  manutencao: 'Objetivo: manter o peso', ganho: 'Objetivo: ganhar peso'
};

// Cabeçalho das colunas (cor forte) e fundo das células (cor suave), por refeição.
const COR_CABECALHO: Record<string, string> = {
  cafe: 'bg-primaria', lanche_manha: 'bg-secundaria', almoco: 'bg-secundaria', lanche: 'bg-destaque', jantar: 'bg-superficie-alt'
};
const COR_CELULA: Record<string, string> = {
  cafe: 'bg-primaria-suave', lanche_manha: 'bg-secundaria-suave', almoco: 'bg-secundaria-suave', lanche: 'bg-destaque-suave', jantar: 'bg-trilha'
};

const COR_REFEICAO: Record<string, string> = {
  cafe: 'bg-primaria-suave',
  lanche_manha: 'bg-secundaria-suave',
  almoco: 'bg-secundaria-suave',
  lanche: 'bg-secundaria-suave',
  jantar: 'bg-destaque-suave'
};

// Nome do alimento sem os detalhes da TACO ("Arroz, tipo 1, cozido" → "Arroz").
// Mantém a forma do produto quando ela muda o que se compra ou como se mede (ex.: "Leite em pó").
function nomeCurto(nome: string) {
  const [base, ...resto] = nome.split(',').map((x) => x.trim());
  const forma = resto.find((x) => /^(pó|em pó|extrato|conserva em .*|desidratad[oa])$/i.test(x));
  if (!forma) return base;
  return /^pó$/i.test(forma) ? `${base} em pó` : `${base} (${forma})`;
}

// Peso total da refeição (vem da API; se faltar, soma os ingredientes).
function totalItem(it: Item) {
  return it.totalG ?? it.ingredientes.reduce((t, i) => t + i.gramas, 0);
}

function porcaoTexto(p: number) {
  return p === 1 ? '1 porção' : `${String(p).replace('.', ',')} porções`;
}

function dataCurta(iso: string) {
  return new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' });
}

function diaSemana(iso: string) {
  return new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR', { weekday: 'short' }).replace('.', '');
}

function gramasTexto(g: number) {
  return g >= 1000 ? `${String(Math.round(g / 100) / 10).replace('.', ',')} kg` : `${g} g`;
}

// Plano alimentar, receitas e lista de compras do assinante (CHG-021). Tudo vem do plano gerado no backend.
export default function PlanoAlimentar({ visao }: { visao: 'plano' | 'receitas' | 'compras' }) {
  const [plano, setPlano] = useState<Plano | null>(null);
  const [compras, setCompras] = useState<Compras | null>(null);
  // Itens já comprados: só neste navegador, por semana (conveniência; não vai para o servidor).
  const [comprados, setComprados] = useState<Set<string>>(new Set());
  const [dia, setDia] = useState(1);
  const [aberta, setAberta] = useState<string | null>(null);
  const [erro, setErro] = useState('');
  const [gerando, setGerando] = useState(false);
  const [alternativas, setAlternativas] = useState<{ chave: string; opcoes: Alternativa[] } | null>(null);

  async function carregarSemana(semana?: number) {
    setErro('');
    try {
      const p = await requisitar<Plano>(`/app/plano${semana ? `?semana=${semana}` : ''}`);
      setPlano(p);
      setCompras(null);
      setAlternativas(null);
      // abre no dia de hoje quando a semana exibida é a corrente
      const hoje = p.dias.find((d) => d.data === p.hoje);
      setDia(hoje ? hoje.dia : 1);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Nao foi possivel carregar o plano');
    }
  }

  useEffect(() => {
    carregarSemana();
  }, []);

  useEffect(() => {
    if (visao === 'compras' && plano && !compras) {
      requisitar<Compras>(`/app/plano/compras?semana=${plano.semanaExibida}`).then(setCompras).catch(() => undefined);
    }
  }, [visao, plano, compras]);

  const chaveCompras = plano ? `vivaleve-compras-${plano.inicioSemana}` : '';
  useEffect(() => {
    if (!chaveCompras) return;
    try { setComprados(new Set(JSON.parse(localStorage.getItem(chaveCompras) ?? '[]'))); } catch { setComprados(new Set()); }
  }, [chaveCompras]);

  function alternarComprado(alimento: string) {
    const novo = new Set(comprados);
    if (novo.has(alimento)) novo.delete(alimento); else novo.add(alimento);
    setComprados(novo);
    try { localStorage.setItem(chaveCompras, JSON.stringify([...novo])); } catch { /* sem armazenamento local */ }
  }

  // Em que dias/refeições cada receita aparece na semana.
  const ocorrencias = useMemo(() => {
    const m = new Map<string, { data: string; refeicao: string; nomeRefeicao: string }[]>();
    plano?.dias.forEach((d) => d.itens.forEach((it) => {
      m.set(it.receita, [...(m.get(it.receita) ?? []), { data: d.data, refeicao: it.refeicao, nomeRefeicao: it.nomeRefeicao }]);
    }));
    return m;
  }, [plano]);

  const receitasUnicas = useMemo(() => {
    const mapa = new Map<string, Item>();
    plano?.dias.forEach((d) => d.itens.forEach((it) => {
      if (!mapa.has(it.receita) || it.porcao === 1) mapa.set(it.receita, it);
    }));
    // Na tela de receitas, tudo em 1 porção da receita (no cardápio a quantidade varia por dia).
    const umaPorcao = (it: Item): Item => {
      const f = it.porcao || 1;
      const r = (v: number) => Math.round(v / f);
      return { ...it, porcao: 1, totalG: undefined, kcal: r(it.kcal), proteina: r(it.proteina), carboidrato: r(it.carboidrato),
        gordura: r(it.gordura), fibra: r(it.fibra), ingredientes: it.ingredientes.map((i) => ({ ...i, gramas: r(i.gramas) })) };
    };
    return [...mapa.values()].map(umaPorcao).sort((a, b) => a.nomeReceita.localeCompare(b.nomeReceita));
  }, [plano]);

  async function gerarNovo() {
    setGerando(true);
    setErro('');
    try {
      await requisitar<Plano>('/app/plano/gerar', 'POST');
      await carregarSemana();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Nao foi possivel gerar o plano');
    } finally {
      setGerando(false);
    }
  }

  async function abrirTroca(diaNum: number, refeicao: string) {
    setErro('');
    try {
      const opcoes = await requisitar<Alternativa[]>(
        `/app/plano/alternativas?semana=${plano!.semanaExibida}&dia=${diaNum}&refeicao=${refeicao}`);
      setAlternativas({ chave: `${diaNum}-${refeicao}`, opcoes });
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível buscar alternativas');
    }
  }

  async function trocar(diaNum: number, refeicao: string, receita: string) {
    try {
      setPlano(await requisitar<Plano>('/app/plano/trocar', 'POST', { semana: plano!.semanaExibida, dia: diaNum, refeicao, receita }));
      setAlternativas(null);
      setCompras(null);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível trocar');
    }
  }

  if (erro) return <p className="rounded-cartao bg-destaque-suave p-4">{erro}</p>;
  if (!plano) return <p className="rounded-cartao bg-white p-6 text-texto-2">Montando seu plano…</p>;

  const aviso = (plano.aviso || plano.revisar) && (
    <>
      {plano.aviso && <p className="rounded-botao border border-dashed border-texto-3 bg-white p-3 text-sm text-texto-2">{plano.aviso}</p>}
      {plano.revisar && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-botao bg-destaque-suave p-3 text-sm">
          <p><strong>Hora da revisão:</strong> seu plano tem 3 semanas. Registre peso e cintura em Progresso e gere um novo plano: as metas serão ajustadas pela sua evolução.</p>
          <button type="button" onClick={gerarNovo} disabled={gerando}
            className="rounded-botao bg-primaria px-3 py-2 font-medium disabled:opacity-60">{gerando ? 'Gerando…' : 'Gerar novo plano'}</button>
        </div>
      )}
    </>
  );

  if (plano.estado === 'revisao_necessaria') {
    return (
      <section className="space-y-3 rounded-cartao bg-white p-6">
        <TituloCartao icone="alerta" cor="bg-destaque-suave">Seu plano precisa de revisão</TituloCartao>
        <p className="text-texto-2">
          Para a sua segurança, o seu caso será revisado por um nutricionista antes de liberar o plano.
        </p>
      </section>
    );
  }

  const diaAtual = plano.dias.find((d) => d.dia === dia) ?? plano.dias[0];
  // Colunas da grade: refeições do plano, na ordem do dia.
  const refeicoesSemana = plano.dias[0]?.itens.map((it) => ({ refeicao: it.refeicao, nomeRefeicao: it.nomeRefeicao })) ?? [];
  const selecionada = aberta?.startsWith(`${diaAtual.dia}-`)
    ? diaAtual.itens.find((it) => `${diaAtual.dia}-${it.refeicao}` === aberta) ?? null
    : null;

  const navegacao = (
    <section className="flex flex-wrap items-center justify-between gap-3 rounded-cartao bg-white p-4">
      <button type="button" aria-label="Semana anterior" disabled={plano.semanaExibida <= 1}
        onClick={() => carregarSemana(plano.semanaExibida - 1)}
        className="rounded-botao px-3 py-2 text-xl hover:bg-trilha disabled:opacity-30">‹</button>
      <div className="text-center">
        <p className="font-semibold">
          Semana {plano.semanaExibida} de {plano.totalSemanas}
          {plano.semanaExibida === plano.semanaCorrente && <span className="ml-2 rounded-etiqueta bg-primaria px-2 py-0.5 text-xs">esta semana</span>}
        </p>
        <p className="text-sm text-texto-2">{dataCurta(plano.inicioSemana)} a {dataCurta(plano.fimSemana)} · plano de 3 meses até {new Date(`${plano.fimPlano}T12:00:00`).toLocaleDateString('pt-BR')}</p>
      </div>
      <button type="button" aria-label="Próxima semana" disabled={plano.semanaExibida >= plano.totalSemanas}
        onClick={() => carregarSemana(plano.semanaExibida + 1)}
        className="rounded-botao px-3 py-2 text-xl hover:bg-trilha disabled:opacity-30">›</button>
    </section>
  );

  const proximo = plano.proxima ? (
    <section className="flex flex-wrap items-center justify-between gap-3 rounded-cartao bg-secundaria-suave p-5">
      <div>
        <p className="flex items-center gap-1 text-sm text-texto-2"><Icone nome="calendario" className="h-4 w-4" />Próximo plano alimentar</p>
        <p className="font-semibold">
          Semana {plano.proxima.semana}: {dataCurta(plano.proxima.inicio)} a {dataCurta(plano.proxima.fim)}
        </p>
        <p className="text-sm text-texto-2">Novas receitas e combinações, com as mesmas metas.</p>
      </div>
      <button type="button" onClick={() => carregarSemana(plano.proxima!.semana)}
        className="rounded-botao bg-primaria px-4 py-2 font-medium">Ver semana {plano.proxima.semana}</button>
    </section>
  ) : (
    <section className="rounded-cartao bg-secundaria-suave p-5">
      <p className="font-semibold">Esta é a última semana do seu plano de 3 meses.</p>
      <p className="text-sm text-texto-2">Ao final, um novo plano será montado com seus dados atualizados.</p>
    </section>
  );

  if (visao === 'compras') {
    return (
      <div className="space-y-4">
        {aviso}
        {navegacao}
        <section className="space-y-4 rounded-cartao bg-white p-4 md:p-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <TituloCartao icone="carrinho">Lista de compras da semana {plano.semanaExibida}</TituloCartao>
            {compras && (
              <span className="rounded-etiqueta bg-trilha px-2.5 py-1 text-xs font-medium text-texto-2">
                {compras.semana.reduce((t, g) => t + g.itens.filter((i) => comprados.has(i.alimento)).length, 0)} de {compras ? compras.semana.reduce((t, g) => t + g.itens.length, 0) : 0} no carrinho
              </span>
            )}
          </div>
          <div className="flex items-start gap-3 rounded-botao bg-secundaria-suave p-3 text-sm">
            <Icone nome="calendario" className="mt-0.5 h-5 w-5 text-texto-2" />
            <p>
              <strong>Esta lista rende 7 dias: de {dataCurta(plano.inicioSemana)} a {dataCurta(plano.fimSemana)}.</strong>{' '}
              <span className="text-texto-2">
                São {plano.dias.reduce((t, d) => t + d.itens.length, 0)} refeições para 1 pessoa (você), seguindo o plano da semana {plano.semanaExibida}.
                Itens perecíveis, como frutas, verduras e carnes frescas, podem ser comprados em duas vezes.
                Para a semana seguinte, avance com a seta acima e veja a nova lista.
              </span>
            </p>
          </div>
          {compras && (
            <div className="h-1.5 overflow-hidden rounded-full bg-trilha">
              <div className="h-full rounded-full bg-primaria transition-all"
                style={{ width: `${(100 * compras.semana.reduce((t, g) => t + g.itens.filter((i) => comprados.has(i.alimento)).length, 0)) / Math.max(1, compras ? compras.semana.reduce((t, g) => t + g.itens.length, 0) : 0)}%` }} />
            </div>
          )}
          {!compras ? (
            <p className="text-texto-2">Calculando…</p>
          ) : (
            <div className="grid items-start gap-3 md:grid-cols-2">
              {compras.semana.map((g) => (
                <div key={g.grupo} className="rounded-cartao bg-trilha p-3">
                  <h3 className="mb-2 flex items-center gap-2 px-1 text-sm font-semibold">
                    <span className="flex h-7 w-7 items-center justify-center rounded-botao bg-white text-texto-2"><Icone nome={ICONE_GRUPO(g.grupo)} className="h-4 w-4" /></span>
                    {g.grupo.replace(/\s*\(.*\)$/, '')}
                    <span className="ml-auto text-xs font-normal text-texto-3">{g.itens.length}</span>
                  </h3>
                  <ul className="space-y-1.5">
                    {g.itens.map((i) => {
                      const ok = comprados.has(i.alimento);
                      const nome = nomeCurto(i.alimento); const detalhe = i.alimento.split(',').slice(1);
                      return (
                        <li key={i.alimento}>
                          <button type="button" onClick={() => alternarComprado(i.alimento)} aria-pressed={ok}
                            className={`flex w-full items-center gap-3 rounded-botao bg-white px-3 py-2 text-left text-sm transition ${ok ? 'opacity-55' : 'hover:bg-superficie-alt/50'}`}>
                            <span className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-md border ${ok ? 'border-primaria bg-primaria' : 'border-superficie-alt'}`}>
                              {ok && <Icone nome="check" className="h-3.5 w-3.5" />}
                            </span>
                            <span className={`min-w-0 flex-1 ${ok ? 'line-through' : ''}`}>
                              <span className="block font-medium leading-tight">{nome}</span>
                              {detalhe.length > 0 && <span className="block truncate text-xs text-texto-2">{detalhe.join(',').trim()}</span>}
                            </span>
                            <span className="shrink-0 rounded-etiqueta bg-trilha px-2 py-0.5 text-xs font-semibold">
                              {g.grupo.startsWith('Bebidas') ? `${i.gramas} ml` : gramasTexto(i.gramas)}
                            </span>
                          </button>
                        </li>
                      );
                    })}
                  </ul>
                </div>
              ))}
            </div>
          )}
          <p className="text-xs text-texto-2">Quantidades somadas das refeições dos 7 dias desta semana, no peso indicado na receita (pronto ou cru). Toque num item para marcar como comprado.</p>
        </section>
      </div>
    );
  }

  if (visao === 'receitas') {
    const aberto = receitasUnicas.find((it) => it.receita === aberta) ?? null;
    return (
      <div className="space-y-4">
        {aviso}
        {navegacao}
        <section className="space-y-4 rounded-cartao bg-white p-4 md:p-6">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <TituloCartao icone="receita">Receitas da semana {plano.semanaExibida}</TituloCartao>
            <span className="rounded-etiqueta bg-trilha px-2.5 py-1 text-xs font-medium text-texto-2">{receitasUnicas.length} receitas</span>
          </div>
          <p className="text-sm text-texto-2">Todas as receitas do seu cardápio desta semana, com os valores de <strong className="text-texto">1 porção</strong>. No Plano alimentar, a quantidade de cada dia já vem ajustada à sua meta. Toque numa receita para ver os ingredientes e o modo de preparo.</p>
          <div className="grid grid-flow-row-dense items-start gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {receitasUnicas.map((it) => {
              const onde = ocorrencias.get(it.receita) ?? [];
              const ativo = aberta === it.receita;
              return (
                <Fragment key={it.receita}>
                <button type="button" onClick={() => setAberta(ativo ? null : it.receita)}
                  className={`flex flex-col gap-3 rounded-cartao p-4 text-left transition ${ativo ? 'bg-white ring-2 ring-primaria' : 'bg-trilha hover:bg-superficie-alt/70'}`}>
                  <div className="flex items-start gap-3">
                    <span className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-botao ${COR_CABECALHO[it.refeicao] ?? 'bg-white'}`}>
                      <Icone nome={ICONE_REFEICAO[it.refeicao] ?? 'talheres'} className="h-5 w-5" />
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="font-semibold leading-snug">{it.nomeReceita}</p>
                      <p className="mt-1 flex flex-wrap gap-x-3 gap-y-1 text-xs text-texto-2">
                        <span className="inline-flex items-center gap-1"><Icone nome="relogio" className="h-3.5 w-3.5" />{it.tempoMin} min de preparo</span>
                        <span className="inline-flex items-center gap-1"><Icone nome="fogo" className="h-3.5 w-3.5" />{it.kcal} kcal por porção</span>
                      </p>
                    </div>
                  </div>
                  <div className="grid grid-cols-3 gap-1.5 text-center text-xs">
                    <span className="rounded-etiqueta bg-secundaria-suave px-1 py-1.5"><b className="block text-sm">{it.proteina} g</b>proteína</span>
                    <span className="rounded-etiqueta bg-primaria-suave px-1 py-1.5"><b className="block text-sm">{it.carboidrato} g</b>carboidrato</span>
                    <span className="rounded-etiqueta bg-destaque-suave px-1 py-1.5"><b className="block text-sm">{it.gordura} g</b>gordura</span>
                  </div>
                  <p className="text-xs text-texto-2">
                    <span className="font-medium text-texto">No seu cardápio:</span>{' '}
                    {onde.map((o) => `${o.nomeRefeicao} de ${diaSemana(o.data)} ${dataCurta(o.data)}`).join(' · ')}
                  </p>
                </button>
                {/* Detalhe logo abaixo da linha do cartão: o "dense" deixa os vizinhos completarem a linha antes */}
                {ativo && aberto && (
                  <div className="col-span-full scroll-mt-4" ref={(el) => el?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })}>
                    <CartaoReceita item={aberto} aberta aoAlternar={() => setAberta(null)} />
                  </div>
                )}
                </Fragment>
              );
            })}
          </div>
        </section>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {aviso}
      {navegacao}
      <section className="space-y-4 rounded-cartao bg-white p-4 md:p-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            <TituloCartao icone="talheres">Seu plano alimentar</TituloCartao>
            {ESTRATEGIA[plano.metas.estrategia] && (
              <span className="rounded-etiqueta bg-primaria-suave px-2.5 py-1 text-xs font-medium">{ESTRATEGIA[plano.metas.estrategia]}</span>
            )}
          </div>
          <button type="button" onClick={gerarNovo} disabled={gerando}
            className="rounded-botao border border-superficie-alt px-3 py-2 text-sm text-texto-2 hover:bg-trilha disabled:opacity-60">
            {gerando ? 'Gerando…' : 'Gerar novo plano'}
          </button>
        </div>

        {/* Grade da semana: dias nas linhas, refeições nas colunas */}
        <div className="-mx-4 overflow-x-auto px-4 md:mx-0 md:px-0">
          <div className="grid min-w-[760px] gap-2"
            style={{ gridTemplateColumns: `88px repeat(${refeicoesSemana.length}, minmax(0, 1fr))` }}>
            <div />
            {refeicoesSemana.map((r) => (
              <div key={r.refeicao} className={`rounded-botao py-2 text-center text-sm font-medium ${COR_CABECALHO[r.refeicao] ?? 'bg-superficie-alt'}`}>
                {r.nomeRefeicao}
              </div>
            ))}
            {plano.dias.map((d) => (
              <Fragment key={d.dia}>
                <button type="button" onClick={() => setDia(d.dia)}
                  className={`rounded-botao p-2 text-left ${d.dia === dia ? 'bg-primaria-suave ring-2 ring-primaria' : 'bg-trilha'}`}>
                  <span className="block text-sm font-semibold capitalize">{d.data === plano.hoje ? 'Hoje' : diaSemana(d.data)}</span>
                  <span className="block text-xs text-texto-2">{dataCurta(d.data)}</span>
                  <span className="mt-1 block text-xs text-texto-2">{d.kcal.toLocaleString('pt-BR')} kcal</span>
                </button>
                {refeicoesSemana.map((r) => {
                  const it = d.itens.find((x) => x.refeicao === r.refeicao);
                  if (!it) return <div key={r.refeicao} />;
                  const chave = `${d.dia}-${it.refeicao}`;
                  const ativa = aberta === chave;
                  return (
                    <button key={r.refeicao} type="button"
                      onClick={() => { setDia(d.dia); setAberta(ativa ? null : chave); setAlternativas(null); }}
                      className={`flex flex-col overflow-hidden rounded-botao text-left transition ${COR_CELULA[it.refeicao] ?? 'bg-trilha'} ${ativa ? 'ring-2 ring-texto' : 'hover:brightness-95'}`}>
                      <span className="flex h-14 items-center justify-center bg-white/40 text-texto-2">
                        <Icone nome={ICONE_REFEICAO[it.refeicao] ?? 'talheres'} className="h-7 w-7" />
                      </span>
                      <span className="line-clamp-3 px-2 pt-2 text-xs font-medium leading-snug">{it.nomeReceita}</span>
                      <ul className="space-y-0.5 px-2 pt-1.5 text-[11px] leading-tight text-texto-2">
                        {it.ingredientes.map((i) => (
                          <li key={i.alimento} className="flex justify-between gap-1">
                            <span className="truncate">{nomeCurto(i.alimento)}</span>
                            <span className="shrink-0 font-medium text-texto">{i.gramas} {i.unidade ?? 'g'}</span>
                          </li>
                        ))}
                      </ul>
                      <span className="mt-auto px-2 pb-2 pt-1.5 text-[11px] font-medium text-texto-2">{it.kcal} kcal · {totalItem(it)} g</span>
                    </button>
                  );
                })}
              </Fragment>
            ))}
          </div>
        </div>
      </section>

      <section className="space-y-3 rounded-cartao bg-white p-4 md:p-6">
        <h3 className="font-semibold capitalize">
          {diaAtual.data === plano.hoje ? 'Hoje' : diaSemana(diaAtual.data)}, {dataCurta(diaAtual.data)}
        </h3>
        <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          <Meta rotulo="Calorias" valor={diaAtual.kcal} meta={plano.metas.kcal} unidade="kcal" />
          <Meta rotulo="Proteína" valor={diaAtual.proteina} meta={plano.metas.proteinaG} unidade="g" cor="bg-secundaria-suave" />
          <Meta rotulo="Carboidrato" valor={diaAtual.carboidrato} meta={plano.metas.carboidratoG} unidade="g" cor="bg-primaria-suave" />
          <Meta rotulo="Gordura" valor={diaAtual.gordura} meta={plano.metas.gorduraG} unidade="g" cor="bg-destaque-suave" />
        </dl>
        {!selecionada && <p className="text-sm text-texto-2">Toque em uma refeição da grade para ver ingredientes, preparo e opções de troca.</p>}
      </section>

      {selecionada && (
        <CartaoReceita item={selecionada} mostrarRefeicao aberta
          aoAlternar={() => setAberta(null)}
          aoTrocar={() => abrirTroca(diaAtual.dia, selecionada.refeicao)}
          alternativas={alternativas?.chave === `${diaAtual.dia}-${selecionada.refeicao}` ? alternativas.opcoes : null}
          aoEscolher={(receita) => trocar(diaAtual.dia, selecionada.refeicao, receita)}
          aoFecharTroca={() => setAlternativas(null)} />
      )}

      {plano.validacao.alertas.filter((a) => a.startsWith(`Dia ${dia}:`)).map((a) => (
        <p key={a} className="rounded-botao bg-trilha p-3 text-sm text-texto-2">{a}</p>
      ))}
      {plano.observacoes.map((o) => (
        <p key={o} className="rounded-botao bg-trilha p-3 text-sm text-texto-2">{o}</p>
      ))}
      {proximo}
    </div>
  );
}

const ICONE_META: Record<string, string> = { Calorias: 'fogo', 'Proteína': 'proteina', Carboidrato: 'carboidrato', Gordura: 'gordura' };

function ICONE_GRUPO(grupo: string) {
  const g = grupo.toLowerCase();
  if (g.includes('carne') || g.includes('pescado') || g.includes('ovo')) return 'proteina';
  if (g.includes('verdura') || g.includes('fruta') || g.includes('leguminosa')) return 'fibra';
  if (g.includes('cereal')) return 'carboidrato';
  if (g.includes('leite')) return 'gota';
  if (g.includes('bebida')) return 'cafe';
  return 'carrinho';
}

function Meta({ rotulo, valor, meta, unidade, cor = 'bg-trilha' }: {
  rotulo: string; valor: number; meta: number; unidade: string; cor?: string;
}) {
  return (
    <div className={`rounded-botao p-3 ${cor}`}>
      <dt className="flex items-center gap-1.5 text-xs text-texto-2"><Icone nome={ICONE_META[rotulo] ?? 'meta'} className="h-3.5 w-3.5" />{rotulo}</dt>
      <dd className="text-lg font-semibold">{valor.toLocaleString('pt-BR')} <span className="text-sm font-normal">{unidade}</span></dd>
      <dd className="text-xs text-texto-2">meta {Math.round(meta).toLocaleString('pt-BR')} {unidade}</dd>
    </div>
  );
}

function CartaoReceita({ item, aberta, aoAlternar, mostrarRefeicao = false, aoTrocar, alternativas, aoEscolher,
  aoFecharTroca }: {
  item: Item; aberta: boolean; aoAlternar: () => void; mostrarRefeicao?: boolean; aoTrocar?: () => void;
  alternativas?: Alternativa[] | null; aoEscolher?: (receita: string) => void; aoFecharTroca?: () => void;
}) {
  return (
    <section className="overflow-hidden rounded-cartao bg-white">
      <button type="button" onClick={aoAlternar} aria-expanded={aberta}
        className="flex w-full items-start justify-between gap-4 p-5 text-left">
        <div className="space-y-1">
          {mostrarRefeicao && (
            <span className={`rounded-etiqueta px-2 py-0.5 text-xs font-medium ${COR_REFEICAO[item.refeicao] ?? 'bg-trilha'}`}>
              {item.nomeRefeicao}
            </span>
          )}
          <h3 className="font-semibold">{item.nomeReceita}</h3>
          <p className="text-sm text-texto-2">
            {item.tempoMin} min · {totalItem(item)} g no prato · proteína {item.proteina} g · carboidrato {item.carboidrato} g · gordura {item.gordura} g
          </p>
        </div>
        <span className="shrink-0 text-right">
          <span className="block text-lg font-semibold">{item.kcal}</span>
          <span className="block text-xs text-texto-2">kcal</span>
        </span>
      </button>
      {aberta && (
        <div className="space-y-3 border-t border-trilha p-5 text-sm">
          <div>
            <h4 className="mb-1 font-semibold">{mostrarRefeicao && item.totalG !== undefined ? 'Ingredientes na sua quantidade' : 'Ingredientes (1 porção)'}</h4>
            <ul className="space-y-1">
              {item.ingredientes.map((i) => (
                <li key={i.alimento} className="flex justify-between gap-4">
                  <span>{i.alimento} <span className="text-texto-2">· ref.: {i.medida}{item.porcao !== 1 ? ` × ${String(item.porcao).replace('.', ',')}` : ''}</span></span>
                  <span className="shrink-0 font-semibold">{i.gramas} {i.unidade ?? 'g'}</span>
                </li>
              ))}
            </ul>
            <p className="mt-2 rounded-etiqueta bg-secundaria-suave px-3 py-2 text-xs text-texto-2">
              Total da refeição: <strong className="text-texto">{totalItem(item)} g</strong>.
              Use as gramas/ml como limite; a medida caseira é só referência. Água, temperos e sal não entram na conta.
            </p>
          </div>
          <div>
            <h4 className="mb-1 font-semibold">Modo de preparo</h4>
            <p className="text-texto-2">{item.modoPreparo}</p>
          </div>
          {aoTrocar && !alternativas && (
            <button type="button" onClick={aoTrocar}
              className="rounded-botao border border-superficie-alt px-3 py-2 text-texto-2 hover:bg-trilha">
              <span className="inline-flex items-center gap-2"><Icone nome="trocar" className="h-4 w-4" />Trocar esta refeição</span>
            </button>
          )}
          {alternativas && (
            <div className="space-y-2 rounded-botao bg-trilha p-3">
              <p className="font-medium">Escolha uma alternativa com calorias parecidas:</p>
              {alternativas.length === 0 && <p className="text-texto-2">Não há outra opção compatível com suas restrições para esta refeição.</p>}
              {alternativas.map((a) => (
                <button key={a.receita} type="button" onClick={() => aoEscolher?.(a.receita)}
                  className="flex w-full items-center justify-between gap-3 rounded-botao bg-white p-3 text-left hover:ring-2 hover:ring-primaria">
                  <span>
                    <span className="block font-medium">{a.nomeReceita}</span>
                    <span className="block text-xs text-texto-2">{porcaoTexto(a.porcao)} · {a.tempoMin} min · P {a.proteina} g · C {a.carboidrato} g · G {a.gordura} g</span>
                  </span>
                  <span className="shrink-0 font-semibold">{a.kcal} kcal</span>
                </button>
              ))}
              <button type="button" onClick={aoFecharTroca} className="text-texto-2 underline">Manter a refeição atual</button>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
