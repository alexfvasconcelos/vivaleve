import { useState, type FormEvent } from 'react';
import { ApiError, obterCsrf, requisitar } from './api';
import Equipe from './Equipe';
import QrCode2fa from './QrCode2fa';
import QuizNavegacao from './QuizNavegacao';

interface MePainel {
  publicId: string;
  fator2Concluido: boolean;
  totpAtivo: boolean;
  papeis: string[];
}

interface Configuracao2fa {
  segredoBase32: string;
  uriProvisionamento: string;
}

export default function App() {
  const [email, setEmail] = useState('');
  const [senha, setSenha] = useState('');
  const [codigo, setCodigo] = useState('');
  const [me, setMe] = useState<MePainel | null>(null);
  const [configuracao, setConfiguracao] = useState<Configuracao2fa | null>(null);
  const [recuperacoes, setRecuperacoes] = useState<string[]>([]);
  const [erro, setErro] = useState('');

  async function carregarSessao() {
    try {
      const dados = await requisitar<MePainel>('/painel/auth/me');
      setMe(dados);
      return dados;
    } catch {
      setMe(null);
      return null;
    }
  }

  async function entrar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    try {
      await obterCsrf();
      await requisitar('/painel/auth/login', 'POST', { email, senha });
      await carregarSessao();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao entrar');
    }
  }

  async function iniciar2fa() {
    setErro('');
    try {
      setConfiguracao(await requisitar<Configuracao2fa>('/painel/2fa/configurar/iniciar', 'POST'));
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao iniciar 2FA');
    }
  }

  async function confirmar2fa() {
    setErro('');
    try {
      const resposta = await requisitar<{ codigosRecuperacao: string[] }>(
        '/painel/2fa/configurar/confirmar', 'POST', { codigo });
      setRecuperacoes(resposta.codigosRecuperacao);
      setConfiguracao(null);
      await carregarSessao();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Codigo invalido');
    }
  }

  async function validar2fa() {
    setErro('');
    try {
      await requisitar('/painel/2fa/validar', 'POST', { codigo });
      await carregarSessao();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Codigo invalido');
    }
  }

  async function sair() {
    await requisitar('/painel/auth/logout', 'POST');
    setMe(null);
    setConfiguracao(null);
    setRecuperacoes([]);
  }

  return (
    <main className="mx-auto max-w-xl p-6">
      <h1 className="text-2xl font-semibold">Vivaleve · Painel</h1>
      {erro && <p role="alert" className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">{erro}</p>}

      {!me ? (
        <form onSubmit={entrar} className="mt-6 space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          <label className="block text-sm font-medium">
            E-mail
            <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
          </label>
          <label className="block text-sm font-medium">
            Senha
            <input type="password" required value={senha} onChange={(e) => setSenha(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
          </label>
          <button type="submit" className="w-full rounded-lg bg-slate-900 px-4 py-2 text-white">Entrar</button>
        </form>
      ) : !me.fator2Concluido ? (
        <section className="mt-6 space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          <p className="text-sm">Verificacao em duas etapas obrigatoria.</p>
          {!me.totpAtivo && !configuracao && (
            <button type="button" onClick={iniciar2fa}
              className="rounded-lg bg-slate-900 px-4 py-2 text-white">Configurar 2FA</button>
          )}
          {configuracao && (
            <QrCode2fa uri={configuracao.uriProvisionamento} segredo={configuracao.segredoBase32} />
          )}
          {me.totpAtivo && !configuracao && (
            <p className="text-sm text-slate-600">Digite o código de 6 dígitos do seu aplicativo autenticador.</p>
          )}
          <input
            inputMode="numeric"
            placeholder={configuracao ? 'Codigo TOTP de confirmacao' : 'Codigo TOTP ou recuperacao'}
            value={codigo}
            onChange={(e) => setCodigo(e.target.value)}
            className="w-full rounded-lg border border-slate-300 px-3 py-2"
          />
          <div className="flex gap-2">
            <button type="button" onClick={configuracao ? confirmar2fa : validar2fa}
              className="rounded-lg bg-slate-900 px-4 py-2 text-white">Validar</button>
            <button type="button" onClick={sair}
              className="rounded-lg border border-slate-300 px-4 py-2">Sair</button>
          </div>
        </section>
      ) : (
        <div className="mt-6 space-y-6">
        <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          <p className="text-sm text-slate-600">Sessao do painel ativa: {me.publicId}</p>
          <p className="text-sm text-slate-600">Papéis: {me.papeis.join(', ')}</p>
          {recuperacoes.length > 0 && (
            <div className="rounded-lg bg-amber-50 p-3 text-xs">
              <p>Codigos de recuperacao (exibidos uma unica vez):</p>
              <ul className="mt-1 space-y-1 font-mono">{recuperacoes.map((c) => <li key={c}>{c}</li>)}</ul>
            </div>
          )}
          <button type="button" onClick={sair}
            className="rounded-lg border border-slate-300 px-4 py-2">Sair</button>
        </section>
        {me.papeis.includes('admin') && <Equipe />}
        <QuizNavegacao />
        </div>
      )}
    </main>
  );
}
