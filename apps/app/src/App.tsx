import { useEffect, useState, type FormEvent } from 'react';
import AreaAssinante from './AreaAssinante';
import { ApiError, obterCsrf, requisitar } from './api';

interface Me {
  publicId: string;
  papeis: string[];
}

export default function App() {
  const [email, setEmail] = useState('');
  const [senha, setSenha] = useState('');
  const [me, setMe] = useState<Me | null>(null);
  const [erro, setErro] = useState('');
  const [esqueci, setEsqueci] = useState(false);
  const [pedidoEnviado, setPedidoEnviado] = useState(false);

  async function pedirNovaSenha(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    try {
      await obterCsrf();
      await requisitar('/app/auth/recuperar-senha/solicitar', 'POST', { email });
      setPedidoEnviado(true);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Não foi possível enviar o pedido');
    }
  }
  const [status, setStatus] = useState('');

  async function carregarSessao() {
    try {
      setMe(await requisitar<Me>('/app/auth/me'));
    } catch {
      setMe(null);
    }
  }

  // Ao abrir /entrar com sessão já ativa, vai direto para a área do assinante.
  useEffect(() => {
    carregarSessao();
  }, []);

  async function entrar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    setStatus('');
    try {
      await obterCsrf();
      await requisitar('/app/auth/login', 'POST', { email, senha });
      await carregarSessao();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao entrar');
    }
  }

  async function sair() {
    await requisitar('/app/auth/logout', 'POST');
    setMe(null);
  }

  if (me) {
    return <AreaAssinante aoSair={sair} />;
  }

  return (
    <main className="mx-auto max-w-md p-6">
      <h1 className="text-2xl font-semibold">Vivaleve</h1>
      {esqueci ? (
        <form onSubmit={pedirNovaSenha} className="mt-6 space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          {pedidoEnviado ? (
            // Mesma resposta exista ou não a conta, para não revelar quem é assinante.
            <p className="text-sm">Se este e-mail tiver uma conta, você vai receber um link para criar uma nova senha.</p>
          ) : (
            <>
              <p className="text-sm text-slate-600">Informe o e-mail da sua conta. Enviaremos um link para criar uma nova senha.</p>
              <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} aria-label="E-mail"
                className="w-full rounded-lg border border-slate-300 px-3 py-2" />
              {erro && <p role="alert" className="text-sm text-red-700">{erro}</p>}
              <button type="submit" className="w-full rounded-lg bg-slate-900 px-4 py-2 text-white">Enviar link</button>
            </>
          )}
          <button type="button" className="w-full text-sm underline" onClick={() => { setEsqueci(false); setPedidoEnviado(false); }}>
            Voltar para o login
          </button>
        </form>
      ) : (
        <form onSubmit={entrar} className="mt-6 space-y-4 rounded-xl border border-slate-200 bg-white p-5">
          <label className="block text-sm font-medium">
            E-mail
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
            />
          </label>
          <label className="block text-sm font-medium">
            Senha
            <input
              type="password"
              required
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
            />
          </label>
          {erro && <p role="alert" className="text-sm text-red-700">{erro}</p>}
          {status && <p className="text-sm text-slate-600">{status}</p>}
          <button type="submit" className="w-full rounded-lg bg-slate-900 px-4 py-2 text-white">
            Entrar
          </button>
          <button type="button" className="w-full text-sm underline" onClick={() => setEsqueci(true)}>
            Esqueci minha senha
          </button>
        </form>
      )}
    </main>
  );
}
