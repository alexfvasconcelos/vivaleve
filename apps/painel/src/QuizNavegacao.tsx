import { useEffect, useState } from 'react';
import { requisitar } from './api';

interface Etapa {
  etapa: string;
  descricao: string;
  visualizacoes: number;
  com_clique: number;
  respostas: number;
  abandonos: number;
  segundos_medios?: number | null;
}
interface Resumo {
  iniciadas: number;
  concluidas: number;
  abandonadas: number;
  ativas: number;
  encerradas: number;
  inatividadeMinutos: number;
  etapas: Etapa[];
}

export default function QuizNavegacao() {
  const [dados, setDados] = useState<Resumo | null>(null);
  const [erro, setErro] = useState('');
  const [carregando, setCarregando] = useState(false);
  async function atualizar() {
    setCarregando(true);
    setErro('');
    try { setDados(await requisitar<Resumo>('/painel/quiz/navegacao')); }
    catch { setErro('Não foi possível carregar o acompanhamento do quiz. Tente atualizar.'); }
    finally { setCarregando(false); }
  }
  useEffect(() => { void atualizar(); }, []);
  return (
    <section className="space-y-4 rounded-xl border border-slate-200 bg-white p-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg font-semibold">Onde os visitantes param no quiz</h2>
        <button type="button" onClick={() => void atualizar()} disabled={carregando}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm disabled:opacity-50">
          {carregando ? 'Carregando…' : 'Atualizar'}
        </button>
      </div>
      <p className="text-sm text-slate-600">Sessões anônimas ainda retidas, iniciadas nos últimos 7 dias.
        A medição detalhada começa nesta atualização e funciona sem e-mail. Sessões excluídas ou transferidas
        para uma assinatura deixam este relatório. Não representa pessoas únicas.</p>
      {erro && <p role="alert" className="text-sm text-red-700">{erro}</p>}
      {dados && <>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
          {[
            ['Iniciadas', dados.iniciadas], ['Concluídas', dados.concluidas], ['Ativas', dados.ativas],
            ['Possíveis abandonos', dados.abandonadas], ['Encerradas', dados.encerradas],
            ['Conclusão', `${dados.iniciadas ? Math.round(dados.concluidas / dados.iniciadas * 100) : 0}%`]
          ].map(([nome, valor]) => <div key={nome} className="rounded-lg bg-emerald-50 p-3">
            <p className="text-xs text-slate-600">{nome}</p><p className="text-xl font-semibold text-emerald-900">{valor}</p>
          </div>)}
        </div>
        <p className="text-sm text-slate-600">Possível abandono: quiz não concluído e sem atividade por
          {' '}{dados.inatividadeMinutos} minutos. A volta do visitante retira essa classificação.
          As perguntas condicionais podem ser puladas, por isso os totais não formam uma sequência linear.</p>
        {dados.iniciadas === 0 && <p className="rounded-lg bg-slate-50 p-3 text-sm">Ainda não há sessões acompanhadas.</p>}
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <caption className="sr-only">Sessões por etapa do quiz, sem conteúdo das respostas</caption>
            <thead><tr className="border-b text-xs text-slate-600">
              <th className="min-w-48 p-2">Etapa</th><th className="p-2">Viram</th>
              <th className="p-2">Clicaram</th><th className="p-2">Responderam</th>
              <th className="p-2">Pararam aqui</th><th className="p-2">Tempo médio</th>
            </tr></thead>
            <tbody>{dados.etapas.map((e) => <tr key={e.etapa} className="border-b border-slate-100">
              <th scope="row" className="p-2 font-normal">{e.descricao}</th>
              <td className="p-2">{e.visualizacoes}</td><td className="p-2">{e.com_clique}</td>
              <td className="p-2">{e.respostas}</td>
              <td className="p-2 font-semibold text-amber-800">{e.abandonos}</td>
              <td className="whitespace-nowrap p-2">{e.segundos_medios == null ? '—' : `${Math.round(e.segundos_medios)} s`}</td>
            </tr>)}</tbody>
          </table>
        </div>
        <p className="text-xs text-slate-500">Cada sessão conta uma vez por etapa; recarregar a página não aumenta
          “Viram”. Cliques indicam interação com a etapa, sem registrar a opção ou os valores digitados.
          Tempo médio: da exibição à resposta confirmada, quando ambas foram observadas.</p>
      </>}
    </section>
  );
}
