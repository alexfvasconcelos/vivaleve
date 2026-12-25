import { useEffect, useState } from 'react';
import QRCode from 'qrcode';

// QR code da configuração do 2FA, gerado no navegador (a URI nunca sai para serviço externo).
// A chave em texto fica oculta e só aparece se a pessoa pedir.
export default function QrCode2fa({ uri, segredo }: { uri: string; segredo: string }) {
  const [imagem, setImagem] = useState('');
  const [mostrarChave, setMostrarChave] = useState(false);

  useEffect(() => {
    QRCode.toDataURL(uri, { width: 220, margin: 1, errorCorrectionLevel: 'M' })
      .then(setImagem)
      .catch(() => setMostrarChave(true));
  }, [uri]);

  const chaveAgrupada = segredo.replace(/(.{4})/g, '$1 ').trim();

  return (
    <div className="space-y-4">
      <ol className="list-decimal space-y-1 pl-5 text-sm text-slate-700">
        <li>Abra um aplicativo autenticador no celular (Google Authenticator, Microsoft Authenticator, Authy…).</li>
        <li>Toque em <strong>+</strong> e escolha <strong>Ler código QR</strong>.</li>
        <li>Aponte a câmera para o código abaixo e digite o número de 6 dígitos que aparecer.</li>
      </ol>
      {imagem && (
        <img src={imagem} alt="QR code para configurar a verificação em duas etapas" width={220} height={220}
          className="mx-auto rounded-lg border border-slate-200" />
      )}
      {mostrarChave ? (
        <div className="rounded-lg bg-slate-50 p-3 text-center">
          <p className="text-xs text-slate-600">Digite esta chave no aplicativo (tipo: baseada em tempo):</p>
          <p className="mt-1 select-all font-mono text-sm tracking-wider">{chaveAgrupada}</p>
        </div>
      ) : (
        <button type="button" onClick={() => setMostrarChave(true)} className="block w-full text-center text-sm text-slate-600 underline">
          Não consegue ler o código? Mostrar a chave
        </button>
      )}
    </div>
  );
}
