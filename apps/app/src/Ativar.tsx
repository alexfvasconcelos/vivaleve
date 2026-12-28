import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, requisitar } from './api';

const botao =
  'w-full rounded-botao bg-primaria px-4 py-3 font-medium text-texto transition disabled:cursor-not-allowed disabled:bg-superficie-alt disabled:text-texto-3';

// Criação de senha após a confirmação do pagamento (/ativar?token=...) e nova senha pelo link de
// recuperação (/redefinir-senha?token=...): mesma tela, endpoints diferentes.
export default function Ativar() {
  const redefinir = window.location.pathname.startsWith('/redefinir-senha');
  const token = new URLSearchParams(window.location.search).get('token') ?? '';
  const [senha, setSenha] = useState('');
  const [confirmacao, setConfirmacao] = useState('');
  const [erro, setErro] = useState('');
  const [pronto, setPronto] = useState(false);
  const [email, setEmail] = useState('');

  // O e-mail da compra é o usuário de acesso; mostramos para a pessoa saber com o que vai entrar.
  useEffect(() => {
    if (!token || redefinir) return;
    requisitar<{ email: string }>('/app/auth/ativar/email', 'POST', { token })
      .then((r) => setEmail(r.email))
      .catch(() => setEmail(''));
  }, [token, redefinir]);

  const usuario = email && (
    <p className="rounded-botao bg-primaria-suave p-3 text-sm">
      Seu usuário é o seu e-mail: <strong className="break-all">{email}</strong>
    </p>
  );

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    if (senha !== confirmacao) {
      setErro('As senhas não conferem');
      return;
    }
    try {
      if (redefinir) {
        await requisitar('/app/auth/recuperar-senha/redefinir', 'POST', { token, novaSenha: senha });
      } else {
        await requisitar('/app/auth/ativar', 'POST', { token, senha });
      }
      setPronto(true);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Nao foi possivel criar a senha');
    }
  }

  return (
    <main className="min-h-screen bg-fundo px-4 py-8 text-texto">
      <div className="mx-auto max-w-md space-y-6">
        <h1 className="text-center text-2xl font-semibold">Vivaleve</h1>
        {pronto ? (
          <section className="space-y-4 rounded-cartao bg-white p-6 text-center">
            <h2 className="text-xl font-semibold">{redefinir ? 'Senha alterada!' : 'Senha criada!'}</h2>
            {usuario}
            <p className="text-sm text-texto-2">Para entrar, use o seu e-mail e a senha que você acabou de criar.</p>
            <a className={`${botao} block`} href="/entrar">
              Entrar no Vivaleve
            </a>
          </section>
        ) : (
          <form onSubmit={enviar} className="space-y-4 rounded-cartao bg-white p-6">
            <h2 className="text-xl font-semibold">{redefinir ? 'Crie uma nova senha' : 'Crie sua senha'}</h2>
            {usuario}
            <p className="text-sm text-texto-2">Use pelo menos 6 caracteres.</p>
            <input
              className="w-full rounded-botao border border-superficie-alt px-4 py-3"
              type="password"
              autoComplete="new-password"
              placeholder="Nova senha"
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
            />
            <input
              className="w-full rounded-botao border border-superficie-alt px-4 py-3"
              type="password"
              autoComplete="new-password"
              placeholder="Repita a senha"
              value={confirmacao}
              onChange={(e) => setConfirmacao(e.target.value)}
            />
            {erro && <p className="rounded-botao bg-destaque-suave p-3 text-sm">{erro}</p>}
            <button type="submit" className={botao} disabled={!token || senha.length < 6}>
              {redefinir ? 'Salvar nova senha' : 'Criar senha'}
            </button>
          </form>
        )}
      </div>
    </main>
  );
}
