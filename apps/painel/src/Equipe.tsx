import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, requisitar } from './api';

interface Membro {
  publicId: string;
  email: string;
  nome: string | null;
  estado: string;
  papel: string;
  doisFatores: boolean | number;
}

interface Convite {
  publicId: string;
  email: string;
  papel: string;
  expiraEm: string;
}

const PAPEIS: Record<string, string> = { admin: 'Administrador', nutricionista: 'Nutricionista' };

// Equipe do painel (CHG-045). Sem e-mail configurado, o link do convite é copiado e enviado por outro canal.
export default function Equipe() {
  const [membros, setMembros] = useState<Membro[]>([]);
  const [convites, setConvites] = useState<Convite[]>([]);
  const [email, setEmail] = useState('');
  const [papel, setPapel] = useState('nutricionista');
  const [link, setLink] = useState('');
  const [erro, setErro] = useState('');

  async function carregar() {
    try {
      const r = await requisitar<{ membros: Membro[]; convites: Convite[] }>('/painel/admin/equipe');
      setMembros(r.membros);
      setConvites(r.convites);
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao carregar a equipe');
    }
  }

  useEffect(() => {
    carregar();
  }, []);

  async function convidar(evento: FormEvent) {
    evento.preventDefault();
    setErro('');
    setLink('');
    try {
      const r = await requisitar<{ token: string | null }>('/painel/convites', 'POST', { email, papel });
      if (r.token) {
        setLink(`${window.location.origin}/convite?token=${encodeURIComponent(r.token)}`);
        setEmail('');
      } else {
        setErro('Já existe um convite pendente para este e-mail. Revogue o convite abaixo e convide de novo para gerar outro link.');
      }
      await carregar();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao convidar');
    }
  }

  async function revogar(publicId: string) {
    setErro('');
    try {
      await requisitar(`/painel/admin/convites/${publicId}/revogar`, 'POST');
      await carregar();
    } catch (ex) {
      setErro(ex instanceof ApiError ? ex.message : 'Falha ao revogar');
    }
  }

  return (
    <section className="space-y-5 rounded-xl border border-slate-200 bg-white p-5">
      <h2 className="text-lg font-semibold">Equipe</h2>
      {erro && <p role="alert" className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{erro}</p>}

      <form onSubmit={convidar} className="space-y-3">
        <p className="text-sm font-medium">Convidar pessoa</p>
        <input type="email" required placeholder="email@exemplo.com" value={email} onChange={(e) => setEmail(e.target.value)}
          className="w-full rounded-lg border border-slate-300 px-3 py-2" />
        <select value={papel} onChange={(e) => setPapel(e.target.value)}
          className="w-full rounded-lg border border-slate-300 px-3 py-2">
          <option value="nutricionista">Nutricionista</option>
          <option value="admin">Administrador</option>
        </select>
        <button type="submit" className="w-full rounded-lg bg-slate-900 px-4 py-2 text-white">Gerar convite</button>
      </form>

      {link && (
        <div className="space-y-2 rounded-lg bg-emerald-50 p-3 text-sm">
          <p>Convite criado. Envie este link para a pessoa (vale por tempo limitado e só funciona uma vez):</p>
          <p className="break-all font-mono text-xs">{link}</p>
          <button type="button" onClick={() => navigator.clipboard.writeText(link)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1">Copiar link</button>
        </div>
      )}

      <div>
        <p className="mb-2 text-sm font-medium">Membros</p>
        <ul className="divide-y divide-slate-100 text-sm">
          {membros.map((m) => (
            <li key={m.publicId + m.papel} className="flex items-center justify-between py-2">
              <span>
                {m.nome ?? m.email}
                <span className="block text-xs text-slate-500">{m.email}</span>
              </span>
              <span className="text-right text-xs text-slate-600">
                {PAPEIS[m.papel] ?? m.papel}
                <span className="block">{m.doisFatores ? '2FA ativo' : '2FA pendente'}</span>
              </span>
            </li>
          ))}
        </ul>
      </div>

      {convites.length > 0 && (
        <div>
          <p className="mb-2 text-sm font-medium">Convites pendentes</p>
          <ul className="divide-y divide-slate-100 text-sm">
            {convites.map((c) => (
              <li key={c.publicId} className="flex items-center justify-between py-2">
                <span>
                  {c.email}
                  <span className="block text-xs text-slate-500">{PAPEIS[c.papel] ?? c.papel}</span>
                </span>
                <button type="button" onClick={() => revogar(c.publicId)}
                  className="rounded-lg border border-slate-300 px-3 py-1 text-xs">Revogar</button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
