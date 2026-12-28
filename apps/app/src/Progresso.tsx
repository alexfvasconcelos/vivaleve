import { useEffect, useState, type FormEvent, type ReactNode } from 'react';
import { ApiError, requisitar } from './api';
import { Icone, TituloCartao } from './Icones';
import imagemCorpo from './assets/corpo.jpeg';

interface Ponto {
  data: string;
  pesoKg: number;
  toraxCm?: number;
  bracoCm?: number;
  cinturaCm?: number;
  quadrilCm?: number;
  coxaCm?: number;
  imc?: number;
}

interface DiaResumo {
  data: string;
  kcal: number;
  aguaMl?: number;
  sonoHoras?: number;
}

interface DadosProgresso {
  pontos: Ponto[];
  pesoInicialKg?: number;
  metaKg?: number;
  hoje: string;
  dias: DiaResumo[];
  metaKcal?: number;
  metaAguaMl?: number;
  ritmo?: { situacao: 'ok' | 'atencao' | 'aguardando'; mensagem: string };
}

const COR_RITMO = { ok: 'bg-primaria-suave', atencao: 'bg-destaque-suave', aguardando: 'bg-trilha' };

const MEDIDAS = [
  { campo: 'toraxCm', rotulo: 'Tórax' },
  { campo: 'bracoCm', rotulo: 'Braço' },
  { campo: 'cinturaCm', rotulo: 'Cintura' },
  { campo: 'quadrilCm', rotulo: 'Quadril' },
  { campo: 'coxaCm', rotulo: 'Coxa' }
] as const;

type CampoMedida = (typeof MEDIDAS)[number]['campo'];

function numero(n?: number, casas = 1) {
  return n == null ? '—' : n.toLocaleString('pt-BR', { maximumFractionDigits: casas });
}

function diaSemana(iso: string) {
  return new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR', { weekday: 'short' }).replace('.', '');
}

function dataCurta(iso: string) {
  return new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' });
}

function Cartao({ titulo, icone, children, acao, className = '' }: { titulo: string; icone: string; children: ReactNode; acao?: ReactNode; className?: string }) {
  return (
    <section className={`rounded-cartao bg-white p-5 ${className}`}>
      <div className="mb-4 flex items-center justify-between gap-2">
        <TituloCartao icone={icone} className="text-base">{titulo}</TituloCartao>
        {acao}
      </div>
      {children}
    </section>
  );
}

const Etiqueta = ({ texto }: { texto: string }) => (
  <span className="rounded-botao bg-primaria px-3 py-1 text-xs font-medium">{texto}</span>
);

// Figura do corpo (imagem fornecida pelo cliente); os pontos marcam onde cada medida é tomada.
// Coordenadas no tamanho original da imagem (864 × 1152).
function Corpo({ ultimo }: { ultimo?: Ponto }) {
  const marcadores: { campo: CampoMedida; x: number; y: number; lado: 'e' | 'd'; ly: number }[] = [
    { campo: 'toraxCm', x: 430, y: 360, lado: 'd', ly: 290 },
    { campo: 'bracoCm', x: 300, y: 400, lado: 'e', ly: 330 },
    { campo: 'cinturaCm', x: 430, y: 470, lado: 'd', ly: 470 },
    { campo: 'quadrilCm', x: 400, y: 575, lado: 'e', ly: 760 },
    { campo: 'coxaCm', x: 480, y: 720, lado: 'd', ly: 820 }
  ];
  return (
    <svg viewBox="40 90 800 1060" className="mx-auto block h-auto w-full max-w-xl" role="img" aria-label="Medidas corporais">
      <image href={imagemCorpo} x="0" y="0" width="864" height="1152" style={{ mixBlendMode: 'multiply' }} />
      {marcadores.map((m) => {
        const valor = ultimo?.[m.campo];
        const xTexto = m.lado === 'd' ? 835 : 45;
        const ancora = m.lado === 'd' ? 'end' : 'start';
        const xLinha = m.lado === 'd' ? 690 : 190;
        const rotulo = MEDIDAS.find((x) => x.campo === m.campo)!.rotulo;
        return (
          <g key={m.campo}>
            <polyline fill="none" stroke="#FFA157" strokeWidth={3} points={`${m.x},${m.y} ${xLinha},${m.ly} ${xTexto},${m.ly}`} />
            <circle cx={m.x} cy={m.y} r={13} fill="#FFA157" stroke="#fff" strokeWidth={4} />
            <text x={xTexto} y={m.ly - 58} textAnchor={ancora} fontSize="34" fill="#50535A">{rotulo}</text>
            <text x={xTexto} y={m.ly - 12} textAnchor={ancora} fontSize="44" fontWeight="600" fill="#252831">
              {valor != null ? `${numero(valor)} cm` : '—'}
            </text>
          </g>
        );
      })}
    </svg>
  );
}

function GraficoPeso({ pontos, inicial }: { pontos: Ponto[]; inicial?: number }) {
  const serie = [...(inicial != null ? [{ rotulo: 'Início', peso: inicial }] : []),
    ...pontos.map((p) => ({ rotulo: dataCurta(p.data), peso: p.pesoKg }))];
  if (serie.length < 2) return <p className="text-sm text-texto-2">Registre o peso em dias diferentes para ver a curva.</p>;
  const min = Math.min(...serie.map((s) => s.peso)) - 2;
  const max = Math.max(...serie.map((s) => s.peso)) + 2;
  const L = 320, A = 170;
  const x = (i: number) => 16 + (i * (L - 32)) / (serie.length - 1);
  const y = (v: number) => 18 + ((max - v) * (A - 44)) / (max - min);
  const linha = serie.map((s, i) => `${x(i)},${y(s.peso)}`).join(' ');
  return (
    <svg viewBox={`0 0 ${L} ${A}`} className="w-full" aria-label="Evolução do peso" role="img">
      <polygon points={`${x(0)},${A - 24} ${linha} ${x(serie.length - 1)},${A - 24}`} fill="#FFE6B5" opacity={0.6} />
      <polyline points={linha} fill="none" stroke="#FFCB65" strokeWidth={3} />
      {serie.map((s, i) => (
        <g key={i}>
          <circle cx={x(i)} cy={y(s.peso)} r={4} fill="#FFA157" stroke="#fff" strokeWidth={1.5} />
          <text x={x(i)} y={y(s.peso) - 8} textAnchor="middle" fontSize="10" fill="#252831">{numero(s.peso)} kg</text>
          <text x={x(i)} y={A - 6} textAnchor="middle" fontSize="10" fill="#50535A">{s.rotulo}</text>
        </g>
      ))}
    </svg>
  );
}

// Barras verticais simples, com linha de referência opcional (meta).
function Barras({ dados, meta, cor, formato, rotuloMeta }: {
  dados: { rotulo: string; valor?: number }[]; meta?: number; cor: string; formato: (v: number) => string; rotuloMeta?: string;
}) {
  const max = Math.max(meta ?? 0, ...dados.map((d) => d.valor ?? 0)) || 1;
  return (
    <div>
      <div className="relative flex h-44 items-end gap-2">
        {meta != null && (
          <div className="absolute inset-x-0 border-t-2 border-dashed border-primaria" style={{ bottom: `${(meta / max) * 100}%` }}>
            <span className="absolute -top-5 right-0 text-[10px] text-texto-2">{rotuloMeta}</span>
          </div>
        )}
        {dados.map((d, i) => (
          <div key={i} className="flex h-full flex-1 flex-col items-center justify-end">
            {d.valor != null && <span className="mb-1 text-[10px] text-texto-2">{formato(d.valor)}</span>}
            <div className="w-full max-w-8 rounded-t-botao bg-trilha" style={{ height: '100%', position: 'relative' }}>
              <div className={`absolute inset-x-0 bottom-0 rounded-t-botao ${cor}`} style={{ height: `${((d.valor ?? 0) / max) * 100}%` }} />
            </div>
          </div>
        ))}
      </div>
      <div className="mt-2 flex gap-2">
        {dados.map((d, i) => <span key={i} className="flex-1 text-center text-xs capitalize text-texto-2">{d.rotulo}</span>)}
      </div>
    </div>
  );
}

// Progresso (CHG-024): medidas, peso, calorias, sono e hidratação dos últimos 7 dias. Linguagem neutra.
export default function Progresso() {
  const [dados, setDados] = useState<DadosProgresso | null>(null);
  const [erro, setErro] = useState('');
  const [formAberto, setFormAberto] = useState(false);
  const [form, setForm] = useState<Record<string, string>>({ data: '', pesoKg: '' });

  useEffect(() => {
    requisitar<DadosProgresso>('/app/progresso').then((d) => {
      setDados(d);
      setForm((f) => ({ ...f, data: d.hoje }));
    }).catch((ex) => setErro(ex instanceof ApiError ? ex.message : 'Não foi possível carregar'));
  }, []);

  async function salvar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    const num = (v?: string) => (!v || v.trim() === '' ? null : Number(v.replace(',', '.')));
    try {
      setDados(await requisitar<DadosProgresso>('/app/progresso', 'POST', {
        data: form.data, pesoKg: num(form.pesoKg), toraxCm: num(form.toraxCm), bracoCm: num(form.bracoCm),
        cinturaCm: num(form.cinturaCm), quadrilCm: num(form.quadrilCm), coxaCm: num(form.coxaCm)
      }));
      setForm({ data: form.data, pesoKg: '' });
      setFormAberto(false);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível salvar');
    }
  }

  async function remover(data: string) {
    if (!window.confirm(`Remover a medição de ${dataCurta(data)}?`)) return;
    setErro('');
    try {
      setDados(await requisitar<DadosProgresso>(`/app/progresso/${data}`, 'DELETE'));
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível remover');
    }
  }

  if (!dados) return <p className="rounded-cartao bg-white p-6 text-texto-2">{erro || 'Carregando…'}</p>;

  const ultimo = dados.pontos.at(-1);
  const comMedidas = [...dados.pontos].reverse().filter((p) => MEDIDAS.some((m) => p[m.campo] != null)).slice(0, 6);
  const dias = dados.dias ?? [];
  const ultimaComAgua = [...dias].reverse().find((d) => d.aguaMl != null);

  return (
    <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_360px]">
      <div className="min-w-0 space-y-6">
        <section className="rounded-cartao bg-white p-5">
          <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
            <Etiqueta texto={ultimo ? `Último registro: ${dataCurta(ultimo.data)}` : 'Sem registros'} />
            <button type="button" onClick={() => setFormAberto(!formAberto)}
              className="rounded-botao bg-primaria px-4 py-2 text-sm font-medium"><span className="inline-flex items-center gap-1"><Icone nome={formAberto ? 'check' : 'regua'} className="h-4 w-4" />{formAberto ? 'Fechar' : 'Registrar medidas'}</span></button>
          </div>

          {formAberto && (
            <form onSubmit={salvar} className="mb-4 grid gap-3 rounded-botao bg-trilha p-4 sm:grid-cols-4">
              <label className="text-sm">Data
                <input type="date" value={form.data} max={dados.hoje} onChange={(e) => setForm({ ...form, data: e.target.value })}
                  className="mt-1 w-full rounded-botao border border-superficie-alt bg-white px-3 py-2" />
              </label>
              <label className="text-sm">Peso (kg) *
                <input value={form.pesoKg ?? ''} required inputMode="decimal" onChange={(e) => setForm({ ...form, pesoKg: e.target.value })}
                  className="mt-1 w-full rounded-botao border border-superficie-alt bg-white px-3 py-2" />
              </label>
              {MEDIDAS.map((m) => (
                <label key={m.campo} className="text-sm">{m.rotulo} (cm)
                  <input value={form[m.campo] ?? ''} inputMode="decimal" onChange={(e) => setForm({ ...form, [m.campo]: e.target.value })}
                    className="mt-1 w-full rounded-botao border border-superficie-alt bg-white px-3 py-2" />
                </label>
              ))}
              <div className="flex items-end">
                <button type="submit" className="w-full rounded-botao bg-primaria px-4 py-2 font-medium">Salvar</button>
              </div>
            </form>
          )}
          {erro && <p className="mb-4 rounded-botao bg-destaque-suave p-3 text-sm">{erro}</p>}

          {/* Figura em destaque: metade da largura ao lado do peso (empilhada no celular); a altura segue a largura */}
          <div className="grid gap-6 lg:grid-cols-2">
            <div className="rounded-cartao bg-trilha/60 p-4">
              <Corpo ultimo={ultimo} />
            </div>
            <div className="space-y-4 rounded-cartao bg-fundo p-5">
              <TituloCartao icone="balanca" className="text-base">Acompanhamento do peso</TituloCartao>
              <dl className="space-y-3">
                {[['Peso inicial', dados.pesoInicialKg, 'balanca'], ['Peso atual', ultimo?.pesoKg ?? dados.pesoInicialKg, 'grafico'], ['Sua meta', dados.metaKg, 'meta']].map(([r, v, ic]) => (
                  <div key={r as string} className="flex items-baseline justify-between">
                    <dt className="flex items-center gap-1 text-sm text-texto-2"><Icone nome={ic as string} className="h-4 w-4" />{r}</dt>
                    <dd className="text-2xl font-semibold">{numero(v as number | undefined)} <span className="text-sm font-normal text-texto-2">kg</span></dd>
                  </div>
                ))}
              </dl>
              <GraficoPeso pontos={dados.pontos} inicial={dados.pesoInicialKg} />
              {dados.ritmo && (
                <p className={`mt-3 rounded-botao p-3 text-sm ${COR_RITMO[dados.ritmo.situacao]}`}>{dados.ritmo.mensagem}</p>
              )}
            </div>
          </div>

          <div className="mt-6 rounded-cartao bg-fundo p-2 sm:p-4">
            <p className="px-1 pb-1 text-xs text-texto-3">Medidas em cm</p>
            <table className="w-full table-fixed text-xs sm:text-sm">
              <thead>
                <tr className="text-left text-texto-2">
                  <th className="w-12 p-1 font-normal sm:w-16">Data</th>
                  {MEDIDAS.map((m) => <th key={m.campo} className="truncate p-1 text-center font-normal">{m.rotulo}</th>)}
                  <th className="w-7 p-1" />
                </tr>
              </thead>
              <tbody>
                {comMedidas.length === 0 && (
                  <tr><td colSpan={7} className="p-3 text-texto-2">Nenhuma medida registrada ainda.</td></tr>
                )}
                {comMedidas.map((p) => (
                  <tr key={p.data}>
                    <td className="p-1 text-texto-2">{dataCurta(p.data)}</td>
                    {MEDIDAS.map((m) => (
                      <td key={m.campo} className="p-0.5 sm:p-1">
                        <span className="block rounded-etiqueta bg-white px-1 py-1.5 text-center sm:py-2">{numero(p[m.campo])}</span>
                      </td>
                    ))}
                    <td className="p-1">
                      <button type="button" onClick={() => remover(p.data)} aria-label="Remover medição" className="text-texto-2"><Icone nome="lixeira" /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      </div>

      <aside className="space-y-6">
        <Cartao titulo="Calorias consumidas" icone="fogo" acao={<Etiqueta texto="Últimos 7 dias" />}>
          <p className="mb-3 text-sm text-texto-2">Meta diária: {numero(dados.metaKcal, 0)} kcal</p>
          <Barras dados={dias.map((d) => ({ rotulo: diaSemana(d.data), valor: d.kcal || undefined }))}
            meta={dados.metaKcal} cor="bg-secundaria" formato={(v) => numero(v, 0)} rotuloMeta="meta" />
        </Cartao>

        <Cartao titulo="Sono" icone="lua" acao={<Etiqueta texto="Últimos 7 dias" />}>
          <Barras dados={dias.map((d) => ({ rotulo: diaSemana(d.data), valor: d.sonoHoras }))}
            cor="bg-destaque" formato={(v) => `${numero(v)} h`} />
        </Cartao>

        <Cartao titulo="Hidratação" icone="gota" acao={<Etiqueta texto="Últimos 7 dias" />}>
          <div className="mb-4 flex gap-6">
            <div className="flex items-center gap-2">
              <span className="flex h-9 w-9 items-center justify-center rounded-botao bg-trilha text-texto-2"><Icone nome="gota" /></span>
              <div>
                <p className="text-xs text-texto-2">Último registro</p>
                <p className="font-semibold">{ultimaComAgua ? `${numero((ultimaComAgua.aguaMl ?? 0) / 1000)} L` : '—'}</p>
              </div>
            </div>
            <div>
              <p className="text-xs text-texto-2">Meta diária</p>
              <p className="font-semibold">{numero((dados.metaAguaMl ?? 0) / 1000)} L</p>
            </div>
          </div>
          <Barras dados={dias.map((d) => ({ rotulo: diaSemana(d.data), valor: d.aguaMl != null ? d.aguaMl / 1000 : undefined }))}
            meta={dados.metaAguaMl != null ? dados.metaAguaMl / 1000 : undefined} cor="bg-secundaria"
            formato={(v) => `${numero(v)} L`} rotuloMeta="meta" />
        </Cartao>
      </aside>
    </div>
  );
}
