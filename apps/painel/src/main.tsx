import { createRoot } from 'react-dom/client';
import AceitarConvite from './AceitarConvite';
import App from './App';
import './index.css';

const elemento = document.getElementById('root');
if (elemento) {
  createRoot(elemento).render(window.location.pathname.startsWith('/convite') ? <AceitarConvite /> : <App />);
}
