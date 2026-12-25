import type { ReactNode } from 'react';
import {
  ArrowsLeftRight, ArrowsVertical, BookOpenText, BowlFood, CalendarBlank, Carrot, ChartLineUp, Check, Clock, Coffee,
  CreditCard, Drop, DropHalfBottom, Egg, Fire, Footprints, ForkKnife, Grains, Leaf, Lightning, MagnifyingGlass,
  Moon, Notebook, OrangeSlice, PencilSimple, Plus, Pulse, Ruler, Scales, ShoppingCart, SignOut, SquaresFour, Target,
  Trash, User, Warning, type Icon
} from '@phosphor-icons/react';

// Ícones Phosphor (MIT, sem atribuição) no estilo duotone: traço com preenchimento suave.
const ICONES: Record<string, Icon> = {
  balanca: Scales, passos: Footprints, lua: Moon, gota: Drop, talheres: ForkKnife, fogo: Fire, raio: Lightning,
  proteina: Egg, carboidrato: Grains, gordura: DropHalfBottom, fibra: Leaf, calendario: CalendarBlank, relogio: Clock,
  receita: BookOpenText, carrinho: ShoppingCart, cafe: Coffee, prato: BowlFood, maca: OrangeSlice, diario: Notebook,
  regua: Ruler, grafico: ChartLineUp, usuario: User, cartao: CreditCard, lapis: PencilSimple, lixeira: Trash,
  trocar: ArrowsLeftRight, busca: MagnifyingGlass, mais: Plus, check: Check, alerta: Warning, meta: Target,
  altura: ArrowsVertical, atividade: Pulse, painel: SquaresFour, sair: SignOut, legume: Carrot
};

// Ações (editar, remover, adicionar, confirmar…) ficam em traço simples; o resto em duotone.
const SIMPLES = new Set(['lapis', 'lixeira', 'trocar', 'busca', 'mais', 'check', 'sair']);

export function Icone({ nome, className = 'h-4 w-4' }: { nome: string; className?: string }) {
  const C = ICONES[nome] ?? Plus;
  return <C className={`shrink-0 ${className}`} weight={SIMPLES.has(nome) ? 'regular' : 'duotone'} aria-hidden />;
}

// Ícone em fundo cinza-claro, para títulos de cartão.
export function Pastilha({ nome }: { nome: string; cor?: string }) {
  return (
    <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-botao bg-trilha text-texto-2">
      <Icone nome={nome} className="h-[18px] w-[18px]" />
    </span>
  );
}

export function TituloCartao({ icone, children, className = 'text-lg' }: { icone: string; cor?: string; children: ReactNode; className?: string }) {
  return (
    <h2 className={`flex items-center gap-2.5 font-semibold ${className}`}>
      <Pastilha nome={icone} />
      <span>{children}</span>
    </h2>
  );
}

export const ICONE_REFEICAO: Record<string, string> = {
  cafe: 'cafe', lanche_manha: 'maca', almoco: 'prato', lanche: 'maca', jantar: 'lua', outro: 'talheres'
};
