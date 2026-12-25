import { createRoot } from 'react-dom/client';
import App from './App';
import Ativar from './Ativar';
import Quiz from './Quiz';
import './index.css';

// "/" é o quiz público; "/entrar" é o login do assinante; "/ativar" cria a senha após o pagamento.
const elemento = document.getElementById('root');
if (elemento) {
  const caminho = window.location.pathname;
  const tela = caminho.startsWith('/entrar') ? <App /> : caminho.startsWith('/ativar') ? <Ativar /> : <Quiz />;
  createRoot(elemento).render(tela);
}
