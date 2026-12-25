import { createRoot } from 'react-dom/client';
import App from './App';
import './index.css';

const elemento = document.getElementById('root');
if (elemento) {
  createRoot(elemento).render(<App />);
}
