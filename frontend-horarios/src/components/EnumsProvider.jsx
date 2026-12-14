import { useCallback, useEffect, useState } from 'react';
import { apiRequest } from '../api';
import { EnumsContext } from '../enums';

export default function EnumsProvider({ children }) {
  const [catalogos, setCatalogos] = useState(null);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    apiRequest('/api/metadata/enums', { signal: controller.signal })
      .then(async response => {
        if (response.ok) {
          const data = await response.json();
          if (!controller.signal.aborted) setCatalogos(data);
        } else if (response.status !== 401) {
          setFailed(true);
        }
      })
      .catch(error => {
        if (error.name !== 'AbortError') setFailed(true);
      });
    return () => controller.abort();
  }, [attempt]);

  const retry = useCallback(() => {
    setFailed(false);
    setAttempt(current => current + 1);
  }, []);

  if (catalogos) return <EnumsContext.Provider value={catalogos}>{children}</EnumsContext.Provider>;

  return (
    <main className="jaguar-login flex min-h-[100dvh] flex-col items-center justify-center gap-3 bg-white">
      {failed ? (
        <>
          <p role="alert" className="text-sm text-gray-600">No se pudieron cargar los catálogos.</p>
          <button type="button" onClick={retry} className="schedule-action schedule-primary">Reintentar</button>
        </>
      ) : (
        <p role="status" className="text-sm text-gray-500">Cargando catálogos…</p>
      )}
    </main>
  );
}
