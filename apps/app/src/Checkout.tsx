import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, requisitar } from './api';

interface StatusCheckout {
  estado: 'aguardando_pagamento' | 'ativa' | 'cancelada' | 'falha_checkout';
  pagamento?: 'pendente' | 'confirmado' | 'vencido' | 'estornado' | 'cancelado';
  linkPagamento?: string;
  precoCentavos: number;
  meses: number;
  linkAtivacaoDev?: string;
  simulado?: boolean;
}

const botao =
  'w-full rounded-botao bg-primaria px-4 py-3 font-medium text-texto transition disabled:cursor-not-allowed disabled:bg-superficie-alt disabled:text-texto-3';
const campo = 'mt-1 w-full rounded-botao border border-superficie-alt bg-white px-4 py-3 outline-none focus:border-texto-2';

function reais(centavos: number) {
  return (centavos / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}

function mascararCpf(valor: string) {
  const d = valor.replace(/\D/g, '').slice(0, 11);
  return d
    .replace(/^(\d{3})(\d)/, '$1.$2')
    .replace(/^(\d{3})\.(\d{3})(\d)/, '$1.$2.$3')
    .replace(/\.(\d{3})(\d)/, '.$1-$2');
}

// Checkout (CHG-013): o Vivaleve não recebe dados de cartão. Pix, boleto ou cartão são escolhidos
// na página de pagamento do Asaas; a confirmação é acompanhada aqui por consulta ao backend.
export default function Checkout({
  plano,
  nomePlano,
  aoVoltar
}: {
  plano: string;
  nomePlano: string;
  aoVoltar: () => void;
}) {
  const [nome, setNome] = useState('');
  const [email, setEmail] = useState('');
  const [cpf, setCpf] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState('');
  const [jaAssinante, setJaAssinante] = useState(false);
  const [status, setStatus] = useState<StatusCheckout | null>(null);

  useEffect(() => {
    if (!status || status.estado !== 'aguardando_pagamento') return;
    const id = window.setInterval(async () => {
      try {
        setStatus(await requisitar<StatusCheckout>('/app/checkout/status'));
      } catch {
        /* nova tentativa no próximo ciclo */
      }
    }, 5000);
    return () => window.clearInterval(id);
  }, [status]);

  async function iniciar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    setJaAssinante(false);
    setEnviando(true);
    try {
      const r = await requisitar<StatusCheckout>('/app/checkout', 'POST', { plano, nome, email, cpf });
      setStatus(r);
      if (r.linkPagamento) window.open(r.linkPagamento, '_blank', 'noopener');
    } catch (ex) {
      setJaAssinante(ex instanceof ApiError && ex.codigo === 'JA_ASSINANTE');
      setErro(ex instanceof ApiError ? ex.message : 'Nao foi possivel iniciar o pagamento');
    } finally {
      setEnviando(false);
    }
  }

  if (status?.estado === 'ativa') {
    return (
      <section className="space-y-4 rounded-cartao bg-white p-6 text-center">
        <h2 className="text-2xl font-semibold">Pagamento confirmado!</h2>
        <p className="text-texto-2">
          Sua assinatura está ativa. Crie sua senha para acessar seu plano alimentar.
        </p>
        {status.linkAtivacaoDev ? (
          <a className={`${botao} block`} href={status.linkAtivacaoDev}>
            Criar minha senha
          </a>
        ) : (
          <p className="text-texto-2">Enviamos para o seu e-mail o link para criar a senha.</p>
        )}
      </section>
    );
  }

  if (status) {
    return (
      <section className="space-y-4 rounded-cartao bg-white p-6 text-center" aria-live="polite">
        <h2 className="text-2xl font-semibold">Aguardando o pagamento</h2>
        <p className="text-texto-2">
          {status.simulado ? 'Pagamento simulado.' : 'A página de pagamento foi aberta em outra aba.'} {!status.simulado && ' Escolha Pix, boleto ou cartão e conclua por lá.'} Esta
          tela se atualiza sozinha quando o pagamento for confirmado.
        </p>
        {status.pagamento === 'vencido' && (
          <p className="rounded-botao bg-destaque-suave p-3 text-sm">O prazo deste pagamento venceu.</p>
        )}
        {status.linkPagamento && (
          <a className={`${botao} block`} href={status.linkPagamento} target="_blank" rel="noopener noreferrer">
            Abrir a página de pagamento
          </a>
        )}
        <p className="text-sm text-texto-2">
          Pix e cartão costumam ser confirmados em instantes; boleto, em até 3 dias úteis.
        </p>
        {status.simulado && (
          <div className="space-y-2 rounded-botao border border-dashed border-texto-3 p-3">
            <p className="text-xs text-texto-2">Ambiente de desenvolvimento: nenhuma cobrança real foi criada.</p>
            <button
              type="button"
              className={botao}
              onClick={async () => {
                try {
                  setStatus(await requisitar<StatusCheckout>('/app/checkout/simular-confirmacao', 'POST'));
                } catch (ex) {
                  setErro(ex instanceof ApiError ? ex.message : 'Falha ao simular');
                }
              }}
            >
              Simular pagamento confirmado
            </button>
            {erro && <p className="text-sm">{erro}</p>}
          </div>
        )}
      </section>
    );
  }

  return (
    <form onSubmit={iniciar} className="space-y-4 rounded-cartao bg-white p-6">
      <button type="button" className="text-sm text-texto-2 underline" onClick={aoVoltar}>
        ← Voltar aos planos
      </button>
      <h2 className="text-xl font-semibold">Plano {nomePlano}</h2>
      <label className="block text-sm font-medium">
        Nome completo
        <input className={campo} required autoComplete="name" value={nome} onChange={(e) => setNome(e.target.value)} />
      </label>
      <label className="block text-sm font-medium">
        E-mail
        <input
          className={campo}
          type="email"
          required
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
        />
      </label>
      <label className="block text-sm font-medium">
        CPF
        <input
          className={campo}
          required
          inputMode="numeric"
          value={cpf}
          onChange={(e) => setCpf(mascararCpf(e.target.value))}
          placeholder="000.000.000-00"
        />
        <span className="mt-1 block text-xs text-texto-2">Exigido para emitir a cobrança. Fica protegido com criptografia.</span>
      </label>
      {erro && (
        <p className="rounded-botao bg-destaque-suave p-3 text-sm">
          {erro}
          {jaAssinante && (
            <a className="mt-2 block font-semibold underline" href="/entrar">
              Entrar na minha conta
            </a>
          )}
        </p>
      )}
      <button type="submit" className={botao} disabled={enviando || cpf.replace(/\D/g, '').length !== 11}>
        {enviando ? 'Preparando o pagamento…' : 'Ir para o pagamento'}
      </button>
      <p className="text-center text-xs text-texto-2">
        Você escolhe Pix, boleto ou cartão na página segura do Asaas. Não guardamos dados de cartão.
      </p>
    </form>
  );
}
