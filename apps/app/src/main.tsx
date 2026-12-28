import { createRoot } from 'react-dom/client';
import App from './App';
import Ativar from './Ativar';
import Quiz from './Quiz';
import { requisitar } from './api';
import './index.css';

// "/" é o quiz público; "/entrar" é o login do assinante; "/ativar" cria a senha após o pagamento.
// Na raiz, quem já tem sessão ativa no aparelho vai direto para a área do assinante, sem ver o quiz.
const elemento = document.getElementById('root');
if (elemento) {
  const caminho = window.location.pathname;
  const raiz = createRoot(elemento);
  if (caminho.startsWith('/entrar')) raiz.render(<App />);
  else if (caminho.startsWith('/ativar') || caminho.startsWith('/redefinir-senha')) raiz.render(<Ativar />);
  else
    requisitar('/app/auth/me')
      .then(() => window.location.replace('/entrar'))
      .catch(() => raiz.render(<Quiz />));
}
