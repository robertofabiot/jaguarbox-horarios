import { useEffect, useRef, useState } from 'react';
import { Eye, EyeOff, Layers } from 'lucide-react';
import { apiRequest } from '../api';

export default function LoginScreen({ onLogin, expired }) {
  const [visible, setVisible] = useState(false);
  const [recovering, setRecovering] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const pending = useRef(null);

  useEffect(() => () => pending.current?.abort(), []);

  async function signIn(event) {
    event.preventDefault();
    if (busy) return;
    const form = event.currentTarget;
    const fields = new FormData(form);
    const controller = new AbortController();
    pending.current = controller;
    setError('');
    setBusy(true);

    try {
      const response = await apiRequest('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ correo: fields.get('correo').trim(), password: fields.get('password') }),
        signal: controller.signal,
      });
      if (response.status === 401 || response.status === 400) {
        setError('Usuario o contraseña incorrectos.');
      } else if (response.status === 403) {
        const body = await response.json().catch(() => null);
        setError(body?.detalles?.[0] ?? 'Tu cuenta está desactivada.');
      } else if (!response.ok) {
        setError('No pudimos iniciar sesión. Intenta de nuevo.');
      } else {
        const { token, rol, facultadId, codigoCarrera } = await response.json();
        if (!token || !rol) {
          setError('El servidor devolvió una sesión inválida.');
          return;
        }
        form.reset();
        onLogin(token, { rol, facultadId, codigoCarrera });
      }
    } catch (requestError) {
      if (requestError.name !== 'AbortError') setError('No se pudo conectar con el servidor.');
    } finally {
      if (!controller.signal.aborted) setBusy(false);
    }
  }

  return (
    <main className="jaguar-login flex min-h-[100dvh] flex-col items-center justify-center bg-white p-4">
      <div className="mb-9 flex items-center gap-3 text-[#009ca9]">
        <span className="flex h-12 w-12 items-center justify-center rounded-xl bg-[#009ca9] text-white shadow-md"><Layers size={22} /></span>
        <h1 className="text-4xl font-bold tracking-tight">JaguarBox</h1>
      </div>
      <div className="w-full max-w-[420px] rounded-xl border border-gray-100 bg-white p-8 shadow-[0_4px_32px_rgba(0,0,0,0.10)]">
        {recovering ? (
          <div className="space-y-4">
            <h2 className="text-xl font-bold">Recuperar contraseña</h2>
            <p className="text-sm text-gray-600">Para recuperar tu cuenta, comunícate con la administración del sistema.</p>
            <button type="button" onClick={() => setRecovering(false)} className="text-xs font-medium text-[#007b85] hover:underline">Volver al inicio de sesión</button>
          </div>
        ) : (
          <form onSubmit={signIn} className="space-y-4">
            {expired && !error && <p role="status" className="text-sm text-gray-600">Tu sesión terminó. Inicia sesión de nuevo.</p>}
            <label className="login-field">
              <input type="email" name="correo" autoComplete="username" placeholder=" " required />
              <span>Usuario</span>
            </label>
            <div className="relative">
              <label className="login-field">
                <input type={visible ? 'text' : 'password'} name="password" autoComplete="current-password" placeholder=" " required className="pr-10" />
                <span>Contraseña</span>
              </label>
              <button type="button" onClick={() => setVisible(current => !current)}
                aria-label={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                className="absolute right-4 top-1/2 -translate-y-1/2 text-gray-500 hover:text-[#009ca9]">
                {visible ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
            <div className="text-right">
              <button type="button" disabled={busy} onClick={() => setRecovering(true)} className="text-xs text-[#007b85] hover:underline">¿Olvidaste tu contraseña?</button>
            </div>
            <button type="submit" disabled={busy} className="w-full rounded-lg bg-[#009ca9] py-3 text-sm font-bold text-white hover:bg-[#008897] disabled:opacity-60">
              {busy ? 'Iniciando sesión…' : 'Iniciar sesión'}
            </button>
            {error && <p role="alert" className="text-center text-sm font-medium text-[#D32F2F]">{error}</p>}
          </form>
        )}
      </div>
    </main>
  );
}
