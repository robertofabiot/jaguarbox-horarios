const API_ORIGIN = new URL(import.meta.env.VITE_API_URL || 'http://localhost:8080').origin;
// sessionStorage: el token sobrevive a recargar la página, pero no a cerrar la pestaña
// ni se comparte con otras pestañas.
const TOKEN_KEY = 'jaguarbox.token';
let session;

export function savedToken() {
  try {
    return sessionStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function startSession(token, onExpire) {
  session?.controller.abort();
  session = { token, onExpire, controller: new AbortController() };
  try {
    sessionStorage.setItem(TOKEN_KEY, token);
  } catch {
    // Sin almacenamiento disponible, la sesión dura hasta recargar la página.
  }
}

export function endSession() {
  const previous = session;
  session = undefined;
  previous?.controller.abort();
  try {
    sessionStorage.removeItem(TOKEN_KEY);
  } catch {
    // Nada que borrar.
  }
}

export async function apiRequest(path, options = {}) {
  const url = new URL(path, API_ORIGIN);
  if (url.origin !== API_ORIGIN || !url.pathname.startsWith('/api/')) {
    throw new Error('Ruta de API no válida.');
  }

  const active = url.pathname === '/api/auth/login' ? undefined : session;
  const headers = new Headers(options.headers);
  if (active) headers.set('Authorization', `Bearer ${active.token}`);
  const signal = active && options.signal
    ? AbortSignal.any([active.controller.signal, options.signal])
    : active?.controller.signal ?? options.signal;
  // En la demo publicada no hay backend: responde uno simulado con datos de ejemplo.
  const response = import.meta.env.VITE_DEMO === 'true'
    ? await (await import('./demo/mockServer.js')).mockFetch(url, { ...options, headers, signal })
    : await fetch(url, { ...options, headers, signal, cache: 'no-store', redirect: 'error' });

  if (response.status === 401 && active && active === session) {
    active.onExpire();
  }
  return response;
}
