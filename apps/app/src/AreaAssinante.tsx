import { useEffect, useState } from 'react';
import { requisitar } from './api';
import Diario from './Diario';
import { Icone } from './Icones';
import MinhaConta from './MinhaConta';
import Painel from './Painel';
import PlanoAlimentar from './PlanoAlimentar';
import Progresso from './Progresso';

interface Resumo {
  nome: string | null;
  assinatura?: {
    plano: string;
    estado: string;
    precoCentavos: number;
    meses: number;
    ativadaEm?: string;
    proximaCobranca?: string;
    arrependimentoAte?: string;
  };
  perfil?: {
    alturaCm?: number;
    pesoKg?: number;
    metaKg?: number;
    imc?: number;
    preferencias?: Record<string, string[]>;
  };
}

const ROTULOS_PREFERENCIA: Record<string, string> = {
  objetivos: 'Objetivos',
  refeicoes_dia: 'Refeições por dia',
  tipo_alimentacao: 'Tipo de alimentação',
  restricoes: 'Evita',
  tempo_cozinhar: 'Tempo para cozinhar'
};

function numero(n?: number) {
  return n == null ? '—' : String(n).replace('.', ',');
}

const MENU = [
  { id: 'inicio', rotulo: 'Painel', pronto: true },
  { id: 'plano', rotulo: 'Plano alimentar', pronto: true },
  { id: 'receitas', rotulo: 'Receitas', pronto: true },
  { id: 'compras', rotulo: 'Lista de compras', pronto: true },
  { id: 'diario', rotulo: 'Diário alimentar', pronto: true },
  { id: 'progresso', rotulo: 'Progresso', pronto: true },
  { id: 'assinatura', rotulo: 'Minha conta', pronto: true }
];



function reais(centavos: number) {
  return (centavos / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}

const ICONE_MENU: Record<string, string> = {
  inicio: 'painel', plano: 'talheres', receitas: 'receita', compras: 'carrinho', diario: 'diario',
  progresso: 'grafico', assinatura: 'usuario'
};

const TITULO: Record<string, string> = {
  inicio: 'Painel', plano: 'Plano alimentar', receitas: 'Receitas', compras: 'Lista de compras',
  diario: 'Diário alimentar', progresso: 'Progresso', assinatura: 'Minha conta'
};

// Barra inferior do celular (ícones de traço próprios).
const ABAS_CELULAR = [
  { id: 'inicio', rotulo: 'Painel', icone: 'painel' },
  { id: 'plano', rotulo: 'Plano', icone: 'talheres' },
  { id: 'diario', rotulo: 'Diário', icone: 'diario' },
  { id: 'progresso', rotulo: 'Progresso', icone: 'grafico' },
  { id: 'assinatura', rotulo: 'Conta', icone: 'usuario' }
];

function data(iso?: string) {
  return iso ? new Date(`${iso}T12:00:00`).toLocaleDateString('pt-BR') : '—';
}

// Área do assinante.
// Plano, receitas, compras, diário e progresso vêm do backend (CHG-021, CHG-022).
export default function AreaAssinante({ aoSair }: { aoSair: () => void }) {
  const [resumo, setResumo] = useState<Resumo | null>(null);
  const [aba, setAba] = useState('inicio');

  useEffect(() => {
    requisitar<Resumo>('/app/me/resumo').then(setResumo).catch(() => setResumo({ nome: null }));
  }, []);

  const primeiroNome = resumo?.nome?.split(' ')[0];
  const a = resumo?.assinatura;

  const menu = (
    <nav className="space-y-1">
      {MENU.map((item) => (
        <button
          key={item.id}
          type="button"
          disabled={!item.pronto}
          onClick={() => {
            setAba(item.id);
          }}
          className={`flex w-full items-center justify-between gap-2 whitespace-nowrap rounded-botao px-4 py-3 text-left ${aba === item.id ? 'bg-primaria font-medium' : item.pronto ? 'hover:bg-trilha' : 'text-texto-3'}`}
        >
          <span className="flex items-center gap-3"><Icone nome={ICONE_MENU[item.id] ?? 'mais'} />{item.rotulo}</span>
          {!item.pronto && <span className="shrink-0 rounded-etiqueta bg-trilha px-1.5 py-0.5 text-[10px] text-texto-2">em breve</span>}
        </button>
      ))}
      <button type="button" onClick={aoSair} className="mt-6 flex w-full items-center gap-3 rounded-botao px-4 py-3 text-left text-texto-2 hover:bg-trilha">
        <Icone nome="sair" className="h-5 w-5" />
        Sair
      </button>
    </nav>
  );

  const noPlano = aba === 'plano' || aba === 'receitas' || aba === 'compras';

  return (
    <div className="min-h-screen bg-fundo text-texto md:flex">
      <aside className="hidden w-64 shrink-0 bg-white p-5 md:block">
        <p className="mb-8 px-4 text-xl font-semibold">Vivaleve</p>
        {menu}
      </aside>

      {/* Celular: cabeçalho compacto de aplicativo */}
      <header className="sticky top-0 z-20 flex items-center justify-between bg-white/95 px-4 py-3 shadow-[0_1px_0_#EEEEF0] backdrop-blur md:hidden">
        <div>
          <p className="text-xs text-texto-2">Vivaleve</p>
          <h1 className="text-base font-semibold leading-tight">{aba === 'inicio' ? `Olá${primeiroNome ? `, ${primeiroNome}` : ''}!` : TITULO[aba]}</h1>
        </div>
        <button type="button" onClick={aoSair} className="rounded-botao px-3 py-2 text-sm text-texto-2">Sair</button>
      </header>

      <main className={`mx-auto w-full flex-1 space-y-4 px-3 pb-28 pt-3 md:space-y-6 md:p-8 ${aba === 'inicio' ? 'max-w-[1500px]' : 'max-w-5xl'}`}>
        {aba !== 'inicio' && <h1 className="hidden text-2xl font-semibold md:block">{TITULO[aba]}</h1>}

        {/* Plano, receitas e compras como abas internas (principalmente no celular) */}
        {noPlano && (
          <div className="flex rounded-botao bg-white p-1 text-sm md:hidden">
            {[['plano', 'Cardápio'], ['receitas', 'Receitas'], ['compras', 'Compras']].map(([id, rotulo]) => (
              <button key={id} type="button" onClick={() => setAba(id)}
                className={`flex-1 rounded-botao py-2 ${aba === id ? 'bg-primaria font-medium' : 'text-texto-2'}`}>{rotulo}</button>
            ))}
          </div>
        )}

        {aba === 'inicio' && <Painel nome={primeiroNome} irPara={setAba} />}

        {(aba === 'plano' || aba === 'receitas' || aba === 'compras') && <PlanoAlimentar visao={aba} />}
        {aba === 'diario' && <Diario />}
        {aba === 'progresso' && <Progresso />}
        {aba === 'assinatura' && <MinhaConta />}
      </main>

      {/* Celular: barra de abas fixa, como em aplicativo */}
      <nav aria-label="Navegação principal"
        className="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t border-superficie-alt bg-white pb-[env(safe-area-inset-bottom)] md:hidden">
        {ABAS_CELULAR.map((t) => {
          const ativa = t.id === 'plano' ? noPlano : aba === t.id;
          return (
            <button key={t.id} type="button" onClick={() => setAba(t.id)} aria-current={ativa ? 'page' : undefined}
              className="flex flex-col items-center gap-0.5 py-2 text-[11px]">
              <span className={`flex h-7 w-12 items-center justify-center rounded-full ${ativa ? 'bg-primaria' : ''}`}>
                <Icone nome={t.icone} className="h-5 w-5" />
              </span>
              <span className={ativa ? 'font-medium' : 'text-texto-2'}>{t.rotulo}</span>
            </button>
          );
        })}
      </nav>
    </div>
  );
}
