import { useState, type FormEvent } from 'react';
import { ApiError, obterCsrf, requisitar } from './api';

// Página do link de convite (/convite?token=...): a pessoa informa nome e senha e depois entra no painel.
export default function AceitarConvite() {
  const token = new URLSearchParams(window.location.search).get('token') ?? '';
  const [nome, setNome] = useState('');
  const [senha, setSenha] = useState('');
  const [confirmacao, setConfirmacao] = useState('');
  const [erro, setErro] = useState('');
  const [pronto, setPronto] = useState(false);

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    if (senha !== confirmacao) {
      setErro('As senhas não conferem');
      return;
    }
    try {
      await obterCsrf();
      await requisitar('/painel/convites/aceitar', 'POST', { token, nome, senha });
      setPronto(true);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível aceitar o convite');
    }
  }

  return (
    <main className="mx-auto max-w-xl p-6">
      <h1 className="text-2xl font-semibold">Vivaleve · Painel</h1>
      {erro && <p role="alert" className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">{erro}</p>}
      {pronto ? (
        <section className="mt-6 space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          <p>Convite aceito! Entre com o seu e-mail e a senha criada. No primeiro acesso você vai configurar a verificação em duas etapas.</p>
          <a href="/" className="block w-full rounded-lg bg-slate-900 px-4 py-2 text-center text-white">Ir para o login</a>
        </section>
      ) : (
        <form onSubmit={enviar} className="mt-6 space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          <p className="text-sm text-slate-600">Você foi convidado(a) para a equipe. Crie seu acesso. Seu usuário será o e-mail que recebeu o convite.</p>
          <label className="block text-sm font-medium">
            Nome
            <input required value={nome} onChange={(e) => setNome(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
          </label>
          <label className="block text-sm font-medium">
            Senha (mínimo de 6 caracteres)
            <input type="password" required autoComplete="new-password" value={senha} onChange={(e) => setSenha(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
          </label>
          <label className="block text-sm font-medium">
            Repita a senha
            <input type="password" required autoComplete="new-password" value={confirmacao} onChange={(e) => setConfirmacao(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" />
          </label>
          <button type="submit" disabled={!token || senha.length < 6}
            className="w-full rounded-lg bg-slate-900 px-4 py-2 text-white disabled:opacity-50">Criar acesso</button>
        </form>
      )}
    </main>
  );
}
