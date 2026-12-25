export interface CsrfToken {
  headerName: string;
  parameterName: string;
  token: string;
}

export class ApiError extends Error {
  readonly status: number;
  readonly codigo: string;

  constructor(status: number, codigo: string, mensagem: string) {
    super(mensagem);
    this.status = status;
    this.codigo = codigo;
  }
}

export function montarCabecalhos(csrf: CsrfToken | null, comCorpo = false): Record<string, string> {
  const cabecalhos: Record<string, string> = { Accept: 'application/json' };
  if (comCorpo) {
    cabecalhos['Content-Type'] = 'application/json';
  }
  if (csrf) {
    cabecalhos[csrf.headerName] = csrf.token;
  }
  return cabecalhos;
}

let csrfAtual: CsrfToken | null = null;

export async function obterCsrf(): Promise<CsrfToken> {
  const resposta = await fetch('/app/auth/csrf', { credentials: 'include' });
  if (!resposta.ok) {
    throw new ApiError(resposta.status, 'CSRF_INDISPONIVEL', 'Nao foi possivel iniciar sessao segura');
  }
  csrfAtual = (await resposta.json()) as CsrfToken;
  return csrfAtual;
}

export async function requisitar<T = unknown>(
  caminho: string,
  metodo: 'GET' | 'POST' | 'PUT' | 'DELETE' = 'GET',
  corpo?: unknown,
  tentativa = 0
): Promise<T> {
  if (!csrfAtual && metodo !== 'GET') {
    await obterCsrf();
  }
  const resposta = await fetch(caminho, {
    method: metodo,
    credentials: 'include',
    headers: montarCabecalhos(csrfAtual, corpo !== undefined),
    body: corpo === undefined ? undefined : JSON.stringify(corpo)
  });
  if (resposta.status === 204) {
    return undefined as T;
  }
  const dados = await resposta.json().catch(() => ({}));
  if (!resposta.ok) {
    // 403 sem código = token CSRF recusado (ex.: sessão expirou com a página aberta):
    // renova o token e repete o pedido uma única vez.
    if (resposta.status === 403 && metodo !== 'GET' && !dados.codigo && tentativa === 0) {
      csrfAtual = null;
      return requisitar<T>(caminho, metodo, corpo, 1);
    }
    if (resposta.status === 403 && dados.codigo === 'CSRF_INVALIDO') {
      csrfAtual = null;
    }
    throw new ApiError(resposta.status, String(dados.codigo ?? 'ERRO'), String(dados.mensagem ?? 'Falha na requisicao'));
  }
  return dados as T;
}
