import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, requisitar } from './api';
import { Icone, TituloCartao } from './Icones';

interface Opcao {
  codigo: string;
  texto: string;
  exclusiva: boolean;
}

interface Campo {
  texto: string;
  tipo: 'unica' | 'multipla' | 'numero';
  minimo: number | null;
  maximo: number | null;
  unidade: string | null;
  opcoes: Opcao[];
}

interface Perfil {
  nome: string | null;
  valores: Record<string, unknown>;
  campos: Record<string, Campo>;
  planoRefeito?: boolean;
}

interface Assinatura {
  plano?: string;
  estado?: string;
  precoCentavos?: number;
  meses?: number;
  ativadaEm?: string;
  proximaCobranca?: string;
  acessoAte?: string;
  arrependimentoAte?: string;
  formaPagamento?: string;
  podeReembolso?: boolean;
  podeCancelar?: boolean;
  reembolso?: { estado: string; valorCentavos: number };
}

const ROTULO: Record<string, string> = {
  peso_atual: 'Peso atual', peso_desejado: 'Peso desejado', altura: 'Altura', nivel_atividade: 'Nível de atividade',
  refeicoes_dia: 'Refeições por dia', tipo_alimentacao: 'Tipo de alimentação', restricoes: 'Alimentos que evita',
  tempo_cozinhar: 'Tempo para cozinhar', habilidade_culinaria: 'Habilidade na cozinha',
  atividade_fisica: 'Atividade física', treino_dias: 'Dias de treino por semana', treino_horario: 'Horário do treino',
  faz_cardio: 'Faz cardio ou caminhada', caminhada_frequencia: 'Dias de caminhada ou corrida',
  objetivo_academia: 'Objetivo', objetivo_geral: 'Objetivo'
};

// Campos que dependem da atividade física (mesma lógica do quiz).
function campoVisivel(codigo: string, form: Record<string, unknown>) {
  const a = form.atividade_fisica as string | undefined;
  switch (codigo) {
    case 'nivel_atividade': return !a || a === 'nenhuma';
    case 'treino_dias': case 'treino_horario': case 'faz_cardio': case 'objetivo_academia': return a === 'academia';
    case 'caminhada_frequencia': return a === 'caminhada';
    case 'objetivo_geral': return !!a && a !== 'academia';
    default: return true;
  }
}

const ICONE_CAMPO: Record<string, string> = {
  peso_atual: 'balanca', peso_desejado: 'meta', altura: 'altura', nivel_atividade: 'atividade', refeicoes_dia: 'talheres',
  tipo_alimentacao: 'fibra', tempo_cozinhar: 'relogio', habilidade_culinaria: 'receita',
  atividade_fisica: 'atividade', treino_dias: 'calendario', treino_horario: 'relogio', faz_cardio: 'passos',
  caminhada_frequencia: 'passos', objetivo_academia: 'meta', objetivo_geral: 'meta'
};

const ESTADO: Record<string, string> = {
  ativa: 'Ativa', cancelada: 'Cancelada', reembolsada: 'Reembolsada', aguardando_pagamento: 'Aguardando pagamento'
};

const ESTADO_REEMBOLSO: Record<string, string> = {
  solicitado: 'solicitado', em_processamento: 'em processamento (devolução por Pix)', concluido: 'concluído',
  falhou: 'com falha — nossa equipe vai concluir manualmente'
};

function reais(c?: number) {
  return c == null ? '—' : (c / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}

function data(iso?: string) {
  return iso ? new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR') : '—';
}

const entrada = 'mt-1 w-full rounded-botao border border-superficie-alt bg-white px-3 py-2';

// Minha conta (CHG-027): editar perfil (refaz o plano quando necessário), cancelar e pedir reembolso.
export default function MinhaConta() {
  const [perfil, setPerfil] = useState<Perfil | null>(null);
  const [form, setForm] = useState<Record<string, unknown>>({});
  const [nome, setNome] = useState('');
  const [assinatura, setAssinatura] = useState<Assinatura | null>(null);
  const [aviso, setAviso] = useState('');
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);
  const [acao, setAcao] = useState<'cancelar' | 'reembolso' | null>(null);
  const [motivo, setMotivo] = useState('');
  const [chavePix, setChavePix] = useState('');

  function aplicarPerfil(p: Perfil) {
    setPerfil(p);
    setNome(p.nome ?? '');
    setForm({ ...p.valores });
  }

  useEffect(() => {
    requisitar<Perfil>('/app/me/perfil').then(aplicarPerfil).catch((ex) => setErro(ex instanceof ApiError ? ex.message : 'Não foi possível carregar o perfil'));
    requisitar<Assinatura>('/app/assinatura').then(setAssinatura).catch(() => undefined);
  }, []);

  async function salvarPerfil(evento: FormEvent) {
    evento.preventDefault();
    if (!perfil) return;
    setErro('');
    setAviso('');
    setSalvando(true);
    const valores: Record<string, unknown> = {};
    for (const [codigo, campo] of Object.entries(perfil.campos)) {
      const v = form[codigo];
      if (!campoVisivel(codigo, form) || v === undefined || v === null || v === '') continue;
      valores[codigo] = campo.tipo === 'numero' ? Number(String(v).replace(',', '.')) : v;
    }
    try {
      const p = await requisitar<Perfil>('/app/me/perfil', 'PUT', { nome, valores });
      aplicarPerfil(p);
      setAviso(p.planoRefeito ? 'Dados salvos. Seu plano alimentar foi refeito com as novas informações.' : 'Dados salvos.');
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível salvar');
    } finally {
      setSalvando(false);
    }
  }

  function alternarMultipla(codigo: string, opcao: Opcao, campo: Campo) {
    const atual = Array.isArray(form[codigo]) ? (form[codigo] as string[]) : [];
    let novo: string[];
    if (atual.includes(opcao.codigo)) novo = atual.filter((c) => c !== opcao.codigo);
    else if (opcao.exclusiva) novo = [opcao.codigo];
    else novo = [...atual.filter((c) => !campo.opcoes.find((o) => o.codigo === c)?.exclusiva), opcao.codigo];
    setForm({ ...form, [codigo]: novo });
  }

  async function confirmarAcao() {
    setErro('');
    try {
      const url = acao === 'reembolso' ? '/app/assinatura/reembolso' : '/app/assinatura/cancelar';
      setAssinatura(await requisitar<Assinatura>(url, 'POST', { motivo: motivo || null, chavePix: chavePix || null }));
      setAviso(acao === 'reembolso' ? 'Reembolso solicitado. Seu acesso foi encerrado.' : 'Assinatura cancelada. Você mantém o acesso até o fim do período pago.');
      setAcao(null);
      setMotivo('');
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível concluir');
    }
  }

  const fimPeriodo = assinatura?.ativadaEm && assinatura.meses
    ? (() => { const d = new Date(`${assinatura.ativadaEm}T12:00:00`); d.setMonth(d.getMonth() + assinatura.meses); d.setDate(d.getDate() - 1); return d.toISOString().slice(0, 10); })()
    : undefined;

  return (
    <div className="space-y-6">
      {aviso && <p className="rounded-botao bg-primaria-suave p-3 text-sm" role="status">{aviso}</p>}
      {erro && <p className="rounded-botao bg-destaque-suave p-3 text-sm" role="alert">{erro}</p>}

      {perfil && (
        <form onSubmit={salvarPerfil} className="space-y-4 rounded-cartao bg-white p-6">
          <TituloCartao icone="usuario">Seus dados</TituloCartao>
          <label className="block text-sm"><span className="flex items-center gap-1"><Icone nome="usuario" className="h-4 w-4" />Nome</span>
            <input value={nome} onChange={(e) => setNome(e.target.value)} className={entrada} />
          </label>
          <div className="grid gap-4 sm:grid-cols-3">
            {(['peso_atual', 'peso_desejado', 'altura'] as const).map((codigo) => {
              const campo = perfil.campos[codigo];
              return campo && (
                <label key={codigo} className="text-sm"><span className="flex items-center gap-1"><Icone nome={ICONE_CAMPO[codigo]} className="h-4 w-4" />{ROTULO[codigo]} ({campo.unidade})</span>
                  <input inputMode="decimal" value={String(form[codigo] ?? '')}
                    onChange={(e) => setForm({ ...form, [codigo]: e.target.value })} className={entrada} />
                </label>
              );
            })}
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            {(['atividade_fisica', 'objetivo_academia', 'objetivo_geral', 'treino_dias', 'treino_horario', 'faz_cardio',
              'caminhada_frequencia', 'nivel_atividade', 'refeicoes_dia', 'tipo_alimentacao', 'tempo_cozinhar', 'habilidade_culinaria'] as const).map((codigo) => {
              const campo = perfil.campos[codigo];
              return campo && campoVisivel(codigo, form) && (
                <label key={codigo} className="text-sm"><span className="flex items-center gap-1"><Icone nome={ICONE_CAMPO[codigo]} className="h-4 w-4" />{ROTULO[codigo]}</span>
                  <select value={String(form[codigo] ?? '')} onChange={(e) => setForm({ ...form, [codigo]: e.target.value })} className={entrada}>
                    {(form[codigo] ?? '') === '' && <option value="">Selecione…</option>}
                    {campo.opcoes.map((o) => <option key={o.codigo} value={o.codigo}>{o.texto}</option>)}
                  </select>
                </label>
              );
            })}
          </div>
          {perfil.campos.restricoes && (
            <fieldset className="text-sm">
              <legend className="flex items-center gap-1"><Icone nome="alerta" className="h-4 w-4" />{ROTULO.restricoes}</legend>
              <div className="mt-2 flex flex-wrap gap-2">
                {perfil.campos.restricoes.opcoes.map((o) => {
                  const marcado = Array.isArray(form.restricoes) && (form.restricoes as string[]).includes(o.codigo);
                  return (
                    <button key={o.codigo} type="button" aria-pressed={marcado}
                      onClick={() => alternarMultipla('restricoes', o, perfil.campos.restricoes)}
                      className={`rounded-botao border px-3 py-2 ${marcado ? 'border-primaria bg-primaria-suave' : 'border-superficie-alt bg-white'}`}>
                      {marcado ? '✓ ' : ''}{o.texto}
                    </button>
                  );
                })}
              </div>
            </fieldset>
          )}
          <p className="text-xs text-texto-2">Mudanças em peso, meta, atividade, objetivo, treino, refeições, dieta, restrições ou tempo refazem o plano alimentar.</p>
          <button type="submit" disabled={salvando}
            className="rounded-botao bg-primaria px-4 py-2 font-medium disabled:bg-superficie-alt disabled:text-texto-3">
            {salvando ? 'Salvando e refazendo o plano…' : 'Salvar alterações'}
          </button>
        </form>
      )}

      {assinatura?.plano && (
        <section className="space-y-4 rounded-cartao bg-white p-6">
          <div className="flex items-center justify-between gap-2">
            <TituloCartao icone="cartao" cor="bg-secundaria">Sua assinatura</TituloCartao>
            <span className={`rounded-etiqueta px-2 py-1 text-xs font-medium ${assinatura.estado === 'ativa' ? 'bg-primaria-suave' : 'bg-destaque-suave'}`}>
              {ESTADO[assinatura.estado ?? ''] ?? assinatura.estado}
            </span>
          </div>
          <dl className="grid gap-4 sm:grid-cols-3">
            <div><dt className="text-sm text-texto-2">Plano</dt><dd className="font-semibold">{assinatura.plano}</dd></div>
            <div><dt className="text-sm text-texto-2">Valor</dt><dd className="font-semibold">{reais(assinatura.precoCentavos)} a cada {assinatura.meses === 1 ? 'mês' : `${assinatura.meses} meses`}</dd></div>
            <div>
              <dt className="text-sm text-texto-2">{assinatura.estado === 'ativa' ? 'Próxima cobrança' : 'Acesso até'}</dt>
              <dd className="font-semibold">{assinatura.estado === 'ativa' ? data(assinatura.proximaCobranca) : assinatura.estado === 'reembolsada' ? 'encerrado' : data(assinatura.acessoAte)}</dd>
            </div>
          </dl>
          {assinatura.reembolso && (
            <p className="rounded-botao bg-trilha p-3 text-sm">
              Reembolso de {reais(assinatura.reembolso.valorCentavos)}: {ESTADO_REEMBOLSO[assinatura.reembolso.estado] ?? assinatura.reembolso.estado}.
            </p>
          )}

          {!acao && (assinatura.podeReembolso || assinatura.podeCancelar) && (
            <div className="flex flex-wrap gap-2">
              {assinatura.podeReembolso && (
                <button type="button" onClick={() => setAcao('reembolso')}
                  className="rounded-botao border border-superficie-alt px-4 py-2 hover:bg-trilha">Desistir e receber reembolso</button>
              )}
              {assinatura.podeCancelar && (
                <button type="button" onClick={() => setAcao('cancelar')}
                  className="rounded-botao border border-superficie-alt px-4 py-2 text-texto-2 hover:bg-trilha">Cancelar assinatura</button>
              )}
            </div>
          )}
          {assinatura.podeReembolso && !acao && (
            <p className="text-xs text-texto-2">Você pode desistir com reembolso integral até {data(assinatura.arrependimentoAte)}.</p>
          )}

          {acao && (
            <div className="space-y-3 rounded-botao bg-trilha p-4">
              <p className="font-medium">
                {acao === 'reembolso'
                  ? `Você receberá ${reais(assinatura.precoCentavos)} de volta e o acesso será encerrado agora.`
                  : `A renovação será cancelada. Você mantém o acesso até ${data(fimPeriodo)}, sem reembolso.`}
              </p>
              {acao === 'reembolso' && assinatura.formaPagamento === 'BOLETO' && (
                <label className="block text-sm">Chave Pix para a devolução (pagamento por boleto)
                  <input value={chavePix} onChange={(e) => setChavePix(e.target.value)} className={entrada} />
                </label>
              )}
              <label className="block text-sm">Quer contar o motivo? (opcional)
                <textarea value={motivo} onChange={(e) => setMotivo(e.target.value)} rows={2} maxLength={300} className={entrada} />
              </label>
              <div className="flex flex-wrap gap-2">
                <button type="button" onClick={confirmarAcao} className="rounded-botao bg-primaria px-4 py-2 font-medium">
                  {acao === 'reembolso' ? 'Confirmar reembolso' : 'Confirmar cancelamento'}
                </button>
                <button type="button" onClick={() => setAcao(null)} className="px-4 py-2 text-texto-2 underline">Voltar</button>
              </div>
            </div>
          )}
        </section>
      )}

      <SeusDados />
    </div>
  );
}

// Direitos do titular (LGPD): baixar uma cópia dos dados e excluir a conta, com confirmação pela senha.
function SeusDados() {
  const [excluindo, setExcluindo] = useState(false);
  const [senha, setSenha] = useState('');
  const [erro, setErro] = useState('');

  async function baixar() {
    setErro('');
    try {
      const dados = await requisitar<unknown>('/app/me/dados');
      const url = URL.createObjectURL(new Blob([JSON.stringify(dados, null, 2)], { type: 'application/json' }));
      const link = document.createElement('a');
      link.href = url;
      link.download = 'meus-dados-vivaleve.json';
      link.click();
      URL.revokeObjectURL(url);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível baixar os dados');
    }
  }

  async function excluir() {
    setErro('');
    try {
      await requisitar('/app/me/excluir-conta', 'POST', { senha });
      window.location.replace('/');
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível excluir a conta');
    }
  }

  return (
    <section className="space-y-4 rounded-cartao bg-white p-6">
      <h2 className="text-lg font-semibold">Seus dados</h2>
      <p className="text-sm text-texto-2">
        Você pode baixar uma cópia de tudo o que guardamos sobre você ou excluir sua conta, conforme a LGPD.
      </p>
      {erro && <p className="rounded-botao bg-destaque-suave p-3 text-sm">{erro}</p>}
      <button type="button" onClick={baixar} className="rounded-botao border border-primaria px-4 py-2 font-medium">
        Baixar meus dados
      </button>
      {!excluindo ? (
        <button type="button" onClick={() => setExcluindo(true)} className="block text-sm text-texto-2 underline">
          Excluir minha conta
        </button>
      ) : (
        <div className="space-y-3 rounded-botao bg-destaque-suave p-4 text-sm">
          <p>
            <strong>Esta ação não pode ser desfeita.</strong> Seu perfil, medições, diário e planos serão apagados. Guardamos
            apenas os registros de pagamento exigidos por lei, sem seu nome e e-mail. Se tiver uma assinatura ativa, cancele-a
            antes.
          </p>
          <input type="password" placeholder="Digite sua senha para confirmar" value={senha} onChange={(e) => setSenha(e.target.value)}
            className="w-full rounded-botao border border-superficie-alt bg-white px-4 py-2" />
          <div className="flex gap-3">
            <button type="button" disabled={!senha} onClick={excluir}
              className="rounded-botao bg-texto px-4 py-2 font-medium text-white disabled:opacity-50">
              Excluir definitivamente
            </button>
            <button type="button" onClick={() => { setExcluindo(false); setSenha(''); }} className="px-4 py-2 underline">
              Voltar
            </button>
          </div>
        </div>
      )}
    </section>
  );
}
