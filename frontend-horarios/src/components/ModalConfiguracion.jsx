import { apiRequest } from '../api';
import { useState, useEffect } from 'react';
import { X, Settings } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';

const INPUT_CLASS = 'w-full px-3 py-2 border border-slate-200 dark:border-slate-600 dark:bg-slate-700 dark:text-white rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-500 text-sm text-slate-700 transition-colors';

// aaaa-mm-dd a dd/mm/aaaa sin pasar por Date, para que la zona horaria no corra la fecha un día.
function formatDate(isoDate) {
  return isoDate ? isoDate.split('-').reverse().join('/') : '';
}

function describePeriod(periodo) {
  return `${periodo.nombre} (${formatDate(periodo.fechaInicio)} – ${formatDate(periodo.fechaFin)})`;
}

async function errorMessages(response) {
  const body = await response.json().catch(() => null);
  const messages = Array.isArray(body) ? body.map(item => item.mensaje) : body?.detalles ?? [];
  return messages.filter(Boolean);
}

export default function ModalConfiguracion({ onClose, isAdmin = false, onPeriodsChanged, onDocentesChanged }) {
  const [config, setConfig] = useState({ diasAlertaEnviado: 3 });
  const [periodos, setPeriodos] = useState([]);
  const [periodoElegidoId, setPeriodoElegidoId] = useState('');
  const [nuevoPeriodo, setNuevoPeriodo] = useState(() => ({
    anio: new Date().getFullYear(), semestre: '1', fechaInicio: '', fechaFin: '',
  }));
  const [periodoError, setPeriodoError] = useState('');
  const [workingPeriod, setWorkingPeriod] = useState(false);
  const [listaPeriodoId, setListaPeriodoId] = useState('');
  const [archivoLista, setArchivoLista] = useState(null);
  const [resumen, setResumen] = useState(null);
  const [listaMensaje, setListaMensaje] = useState('');
  const [listaError, setListaError] = useState('');
  const [importando, setImportando] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [isDark, setIsDark] = useState(document.documentElement.classList.contains('dark'));
  const [initialConfig, setInitialConfig] = useState(null);
  const [showConfirm, setShowConfirm] = useState(false);

  const toggleTheme = () => {
    const next = !isDark;
    setIsDark(next);
    if (next) {
      document.documentElement.classList.add('dark');
      localStorage.setItem('theme', 'dark');
    } else {
      document.documentElement.classList.remove('dark');
      localStorage.setItem('theme', 'light');
    }
  };

  useEffect(() => {
    const controller = new AbortController();
    apiRequest('/api/configuracion', { signal: controller.signal })
      .then(res => {
        if (!res.ok) throw new Error();
        return res.json();
      })
      .then(data => {
        if (controller.signal.aborted) return;
        const own = { diasAlertaEnviado: data.diasAlertaEnviado };
        setConfig({ ...own, periodoActivo: data.periodoActivo });
        setInitialConfig(own);
        setPeriodoElegidoId(data.periodoActivo?.id ?? '');
        setListaPeriodoId(data.periodoActivo?.id ?? '');
        setLoading(false);
      })
      .catch(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!isAdmin) return;
    const controller = new AbortController();
    apiRequest('/api/periodos-academicos', { signal: controller.signal })
      .then(res => res.ok ? res.json() : [])
      .then(data => { if (!controller.signal.aborted) setPeriodos(data); })
      .catch(() => {});
    return () => controller.abort();
  }, [isAdmin]);

  async function reloadPeriods() {
    const res = await apiRequest('/api/periodos-academicos');
    if (res.ok) setPeriodos(await res.json());
  }

  // Cambiar el archivo o el período descarta el resumen anterior.
  function chooseListFile(file) {
    setArchivoLista(file);
    setResumen(null);
    setListaMensaje('');
    setListaError('');
  }

  function chooseListPeriod(id) {
    setListaPeriodoId(id);
    setResumen(null);
    setListaMensaje('');
    setListaError('');
  }

  async function downloadTemplate() {
    setListaError('');
    try {
      const res = await apiRequest('/api/periodos-academicos/docentes/plantilla');
      if (!res.ok) {
        if (res.status !== 401) setListaError('No se pudo descargar la plantilla.');
        return;
      }
      const file = await res.blob();
      const url = URL.createObjectURL(file);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'plantilla-docentes.xlsx';
      document.body.append(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (error) {
      if (error.name !== 'AbortError') setListaError('Error de red al descargar la plantilla.');
    }
  }

  // Revisar no guarda nada; confirmar manda el mismo archivo con ?confirmar=true.
  async function sendList(confirmar) {
    if (!archivoLista || !listaPeriodoId) return;
    setListaError('');
    setListaMensaje('');
    setImportando(true);
    try {
      const formData = new FormData();
      formData.append('archivo', archivoLista);
      const res = await apiRequest(`/api/periodos-academicos/${listaPeriodoId}/docentes/importar${confirmar ? '?confirmar=true' : ''}`, {
        method: 'POST',
        body: formData,
      });
      if (res.ok) {
        const data = await res.json();
        if (confirmar) {
          setResumen(null);
          setListaMensaje(`Lista importada en ${data.periodo}.`);
          await reloadPeriods();
          await onDocentesChanged?.();
        } else {
          setResumen(data);
        }
      } else if (res.status !== 401) {
        setListaError((await errorMessages(res)).join(' ') || 'No se pudo importar la lista.');
      }
    } catch (error) {
      if (error.name !== 'AbortError') setListaError('Error de red al importar la lista.');
    } finally {
      setImportando(false);
    }
  }

  async function useAsActivePeriod() {
    setPeriodoError('');
    setWorkingPeriod(true);
    try {
      const res = await apiRequest('/api/configuracion/periodo-activo', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ periodoAcademicoId: periodoElegidoId }),
      });
      if (res.ok) {
        const data = await res.json();
        setConfig(current => ({ ...current, periodoActivo: data.periodoActivo }));
        // El horario pasa a mostrar el período que se acaba de activar.
        await onPeriodsChanged?.({ irAlActivo: true });
      } else if (res.status !== 401) {
        setPeriodoError((await errorMessages(res))[0] ?? 'No se pudo cambiar el período activo.');
      }
    } catch (error) {
      if (error.name !== 'AbortError') setPeriodoError('Error de red al cambiar el período activo.');
    } finally {
      setWorkingPeriod(false);
    }
  }

  async function deletePeriod() {
    const periodo = periodos.find(item => item.id === periodoElegidoId);
    if (!periodo) return;
    if (!window.confirm(`¿Borrar el período ${periodo.nombre}? También se borran sus versiones 1, que deben estar vacías. Si algún horario ya tiene clases o versiones nuevas, no se borrará.`)) return;
    setPeriodoError('');
    setWorkingPeriod(true);
    try {
      const res = await apiRequest(`/api/periodos-academicos/${periodo.id}`, { method: 'DELETE' });
      if (res.ok) {
        await reloadPeriods();
        setPeriodoElegidoId(config.periodoActivo?.id ?? '');
        await onPeriodsChanged?.();
      } else if (res.status !== 401) {
        setPeriodoError((await errorMessages(res)).join(' ') || 'No se pudo borrar el período.');
      }
    } catch (error) {
      if (error.name !== 'AbortError') setPeriodoError('Error de red al borrar el período.');
    } finally {
      setWorkingPeriod(false);
    }
  }

  async function createPeriod(event) {
    event.preventDefault();
    setPeriodoError('');
    setWorkingPeriod(true);
    try {
      const res = await apiRequest('/api/periodos-academicos', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          anio: Number(nuevoPeriodo.anio),
          semestre: Number(nuevoPeriodo.semestre),
          fechaInicio: nuevoPeriodo.fechaInicio,
          fechaFin: nuevoPeriodo.fechaFin,
        }),
      });
      if (res.ok) {
        await reloadPeriods();
        await onPeriodsChanged?.();
      } else if (res.status !== 401) {
        setPeriodoError((await errorMessages(res)).join(' ') || 'No se pudo crear el período.');
      }
    } catch (error) {
      if (error.name !== 'AbortError') setPeriodoError('Error de red al crear el período.');
    } finally {
      setWorkingPeriod(false);
    }
  }

  const handleSave = async () => {
    setSaving(true);
    try {
      const response = await apiRequest('/api/configuracion', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ diasAlertaEnviado: config.diasAlertaEnviado })
      });
      if (!response.ok) throw new Error();
      onClose();
    } catch {
      alert("Error guardando configuracion");
    } finally {
      setSaving(false);
    }
  };

  const forceCheck = async () => {
    try {
      const response = await apiRequest('/api/notificaciones/trigger', { method: 'POST' });
      if (!response.ok) throw new Error();
      alert("Chequeo forzado ejecutado. Revisa tus notificaciones (recarga si es necesario o espera unos segundos).");
    } catch {
      alert("Error al forzar chequeo");
    }
  };

  const handleClose = () => {
    const isDirty = initialConfig && config.diasAlertaEnviado !== initialConfig.diasAlertaEnviado;
    if (isDirty) {
      setShowConfirm(true);
    } else {
      onClose();
    }
  };

  return (
    <>
    <div className="fixed inset-0 bg-slate-900/50 dark:bg-slate-900/80 flex items-center justify-center z-[100] backdrop-blur-sm p-4">
      <div className="bg-white dark:bg-slate-800 rounded-xl shadow-2xl w-full max-w-md flex flex-col max-h-[90vh] overflow-hidden transition-colors">
        <div className="flex justify-between items-center p-5 border-b border-slate-100 dark:border-slate-700 bg-slate-50 dark:bg-slate-800/80 transition-colors">
          <div className="flex items-center gap-2 text-slate-700 dark:text-slate-200">
            <Settings className="w-5 h-5" />
            <h2 className="text-lg font-bold">Configuración</h2>
          </div>
          <button onClick={handleClose} className="p-1 hover:bg-slate-200 dark:hover:bg-slate-700 rounded-full text-slate-400 dark:text-slate-400 transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>
        
        <div className="p-6 overflow-y-auto">
          {loading ? (
            <div className="text-center text-sm text-slate-500 dark:text-slate-400 py-4">Cargando...</div>
          ) : (
            <div className="space-y-6">
              
              {/* Sección Apariencia */}
              <div>
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100 mb-3 flex items-center gap-2 border-b border-slate-100 dark:border-slate-700 pb-2">
                  Apariencia
                </h3>
                <div className="flex items-center justify-between">
                  <div>
                    <label className="block text-sm font-semibold text-slate-700 dark:text-slate-300">Modo Oscuro</label>
                    <p className="text-xs text-slate-500 dark:text-slate-400">Cambia el tema visual de la aplicación</p>
                  </div>
                  <button 
                    onClick={toggleTheme}
                    className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${isDark ? 'bg-teal-500' : 'bg-slate-300'}`}
                  >
                    <span className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${isDark ? 'translate-x-6' : 'translate-x-1'}`} />
                  </button>
                </div>
              </div>

              {/* Sección Notificaciones */}
              <div>
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100 mb-3 flex items-center gap-2 border-b border-slate-100 dark:border-slate-700 pb-2">
                  Alertas y Notificaciones
                </h3>
                <label className="block text-sm font-semibold text-slate-700 dark:text-slate-300 mb-1">
                  Alerta de clases en "Enviado"
                </label>
                <p className="text-xs text-slate-500 dark:text-slate-400 mb-3 leading-relaxed">
                  ¿Después de cuántos días se debe enviar una notificación si una clase sigue esperando revisión?
                </p>
                <div className="flex items-center gap-3">
                  <input 
                    type="number" 
                    min="1" 
                    max="30"
                    value={config.diasAlertaEnviado}
                    onChange={(e) => setConfig({...config, diasAlertaEnviado: parseInt(e.target.value) || 1})}
                    className="w-20 px-3 py-2 border border-slate-200 dark:border-slate-600 dark:bg-slate-700 dark:text-white rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-500 text-center font-bold text-slate-700 transition-colors"
                  />
                  <span className="text-sm font-medium text-slate-600 dark:text-slate-400">días</span>
                </div>
              </div>
              
              {/* Sección Período académico */}
              <div>
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100 mb-3 flex items-center gap-2 border-b border-slate-100 dark:border-slate-700 pb-2">
                  Período académico
                </h3>
                {isAdmin ? (
                  <div className="space-y-4">
                    <div className="space-y-2">
                      <label htmlFor="periodo-activo" className="block text-xs font-semibold text-slate-700 dark:text-slate-300">Período activo</label>
                      <select id="periodo-activo" value={periodoElegidoId} onChange={e => setPeriodoElegidoId(e.target.value)} className={INPUT_CLASS}>
                        {periodos.map(periodo => <option key={periodo.id} value={periodo.id}>{describePeriod(periodo)}</option>)}
                      </select>
                      <div className="flex flex-wrap items-center gap-2">
                        <button type="button" onClick={useAsActivePeriod}
                          disabled={workingPeriod || !periodoElegidoId || periodoElegidoId === config.periodoActivo?.id}
                          className="px-3 py-2 text-xs font-medium text-white bg-teal-600 hover:bg-teal-700 rounded-lg transition-colors shadow-sm disabled:opacity-50">
                          Usar como período activo
                        </button>
                        <button type="button" onClick={deletePeriod}
                          disabled={workingPeriod || !periodoElegidoId || periodoElegidoId === config.periodoActivo?.id}
                          className="px-3 py-2 text-xs font-medium text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-900/30 rounded-lg transition-colors disabled:opacity-50">
                          Borrar período
                        </button>
                      </div>
                      {periodoElegidoId && periodoElegidoId === config.periodoActivo?.id && (
                        <p className="text-xs text-slate-500 dark:text-slate-400">El período activo no se puede borrar.</p>
                      )}
                    </div>
                    <form onSubmit={createPeriod} className="space-y-3">
                      <h4 className="text-xs font-bold text-slate-700 dark:text-slate-300">Nuevo período</h4>
                      <div className="grid grid-cols-2 gap-3">
                        <div>
                          <label htmlFor="periodo-anio" className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Año</label>
                          <input id="periodo-anio" type="number" min="2000" max="2100" required value={nuevoPeriodo.anio}
                            onChange={e => setNuevoPeriodo({ ...nuevoPeriodo, anio: e.target.value })} className={INPUT_CLASS} />
                        </div>
                        <div>
                          <label htmlFor="periodo-semestre" className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Semestre</label>
                          <select id="periodo-semestre" value={nuevoPeriodo.semestre}
                            onChange={e => setNuevoPeriodo({ ...nuevoPeriodo, semestre: e.target.value })} className={INPUT_CLASS}>
                            <option value="1">I</option>
                            <option value="2">II</option>
                          </select>
                        </div>
                        <div>
                          <label htmlFor="periodo-inicio" className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Fecha de inicio</label>
                          <input id="periodo-inicio" type="date" required value={nuevoPeriodo.fechaInicio}
                            onChange={e => setNuevoPeriodo({ ...nuevoPeriodo, fechaInicio: e.target.value })} className={INPUT_CLASS} />
                        </div>
                        <div>
                          <label htmlFor="periodo-fin" className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Fecha de fin</label>
                          <input id="periodo-fin" type="date" required value={nuevoPeriodo.fechaFin}
                            onChange={e => setNuevoPeriodo({ ...nuevoPeriodo, fechaFin: e.target.value })} className={INPUT_CLASS} />
                        </div>
                      </div>
                      <button type="submit" disabled={workingPeriod}
                        className="px-3 py-2 text-xs font-medium text-teal-700 bg-teal-50 hover:bg-teal-100 border border-teal-200 rounded-lg transition-colors disabled:opacity-50">
                        Crear período
                      </button>
                    </form>
                    <div className="space-y-3">
                      <h4 className="text-xs font-bold text-slate-700 dark:text-slate-300">Docentes del período</h4>
                      <select aria-label="Período de la lista de docentes" value={listaPeriodoId}
                        onChange={e => chooseListPeriod(e.target.value)} className={INPUT_CLASS}>
                        {periodos.map(periodo => <option key={periodo.id} value={periodo.id}>{describePeriod(periodo)}</option>)}
                      </select>
                      {periodos.some(periodo => periodo.id === listaPeriodoId) && (
                        <p className="text-xs text-slate-500 dark:text-slate-400">
                          {periodos.find(periodo => periodo.id === listaPeriodoId).listaDocentesImportada
                            ? 'Lista importada: solo están disponibles los docentes que venían en ella.'
                            : 'Sin lista importada: todos los docentes están disponibles.'}
                        </p>
                      )}
                      <div className="flex flex-wrap items-center gap-2">
                        <button type="button" onClick={downloadTemplate}
                          className="px-3 py-2 text-xs font-medium text-teal-700 dark:text-teal-300 bg-teal-50 dark:bg-teal-900/30 hover:bg-teal-100 dark:hover:bg-teal-900/50 border border-teal-200 dark:border-teal-800 rounded-lg transition-colors">
                          Descargar plantilla
                        </button>
                      </div>
                      <input type="file" accept=".xlsx" aria-label="Archivo con la lista de docentes"
                        onChange={e => chooseListFile(e.target.files[0] ?? null)}
                        className="block w-full text-xs text-slate-600 dark:text-slate-300 file:mr-3 file:rounded-lg file:border-0 file:bg-slate-100 dark:file:bg-slate-700 file:px-3 file:py-2 file:text-xs file:font-medium file:text-slate-700 dark:file:text-slate-200" />
                      <div className="flex flex-wrap items-center gap-2">
                        <button type="button" onClick={() => sendList(false)} disabled={!archivoLista || !listaPeriodoId || importando}
                          className="px-3 py-2 text-xs font-medium text-white bg-teal-600 hover:bg-teal-700 rounded-lg transition-colors shadow-sm disabled:opacity-50">
                          Revisar lista
                        </button>
                        <button type="button" onClick={() => sendList(true)}
                          disabled={!resumen || resumen.errores.length > 0 || importando}
                          className="px-3 py-2 text-xs font-medium text-white bg-teal-600 hover:bg-teal-700 rounded-lg transition-colors shadow-sm disabled:opacity-50">
                          Confirmar importación
                        </button>
                      </div>
                      {resumen && (
                        <div className="space-y-2 text-xs">
                          <p className="font-semibold text-slate-700 dark:text-slate-300">
                            Nuevos: {resumen.nuevos.length} · Actualizados: {resumen.actualizados.length} · Sin cambios: {resumen.sinCambios.length} · No disponibles: {resumen.noDisponibles.length}
                          </p>
                          {resumen.noDisponibles.length > 0 && (
                            <details>
                              <summary className="cursor-pointer text-slate-600 dark:text-slate-400">Ver los docentes no disponibles</summary>
                              <ul className="mt-1 list-disc pl-5 text-slate-600 dark:text-slate-400">
                                {resumen.noDisponibles.map(docente => <li key={docente.id}>{docente.nombreCompleto}</li>)}
                              </ul>
                            </details>
                          )}
                          {resumen.noDisponiblesConClases.length > 0 && (
                            <div className="rounded-lg border border-amber-200 dark:border-amber-800 bg-amber-50 dark:bg-amber-900/30 p-3 text-amber-800 dark:text-amber-300">
                              <p>Estos docentes quedan no disponibles y tienen clases en el período. Las clases se quedan, pero no se podrán exportar hasta cambiar el docente:</p>
                              <ul className="mt-2 space-y-1">
                                {resumen.noDisponiblesConClases.map(item => (
                                  <li key={item.docente.id}>
                                    <span className="font-semibold">{item.docente.nombreCompleto}</span>
                                    <ul className="list-disc pl-5">
                                      {item.clases.map((clase, index) => (
                                        <li key={index}>{clase.materia} grupo {clase.numeroGrupo} · {clase.carrera} · versión {clase.numeroVersion}</li>
                                      ))}
                                    </ul>
                                  </li>
                                ))}
                              </ul>
                            </div>
                          )}
                          {resumen.errores.length > 0 && (
                            <div className="text-rose-600 dark:text-rose-400">
                              <ul className="space-y-0.5">
                                {resumen.errores.map((error, index) => <li key={index}>Fila {error.fila}: {error.mensaje}</li>)}
                              </ul>
                              <p className="mt-1 font-medium">Corrige el archivo y vuelve a revisarlo.</p>
                            </div>
                          )}
                        </div>
                      )}
                      {listaMensaje && <p role="status" className="text-xs font-medium text-teal-700 dark:text-teal-300">{listaMensaje}</p>}
                      {listaError && <p role="alert" className="text-xs font-medium text-rose-600 dark:text-rose-400">{listaError}</p>}
                    </div>
                    {periodoError && <p role="alert" className="text-xs font-medium text-rose-600">{periodoError}</p>}
                  </div>
                ) : (
                  <div>
                    <p className="text-sm text-slate-700 dark:text-slate-300">
                      Período activo: {config.periodoActivo ? describePeriod(config.periodoActivo) : 'sin período activo'}
                    </p>
                    <p className="text-xs text-slate-500 dark:text-slate-400 mt-1">Lo elige el administrador.</p>
                  </div>
                )}
              </div>
            </div>
          )}
        </div>
        
        <div className="p-4 border-t border-slate-100 dark:border-slate-700 bg-slate-50 dark:bg-slate-800/80 flex justify-between gap-2 transition-colors">
          <button 
            onClick={forceCheck}
            className="px-4 py-2 text-sm font-medium text-amber-600 dark:text-amber-400 bg-amber-50 dark:bg-amber-900/30 hover:bg-amber-100 dark:hover:bg-amber-900/50 border border-amber-200 dark:border-amber-800 rounded-lg transition-colors"
          >
            Forzar Chequeo (Test)
          </button>
          
          <div className="flex gap-2">
            <button 
              onClick={handleClose}
              className="px-4 py-2 text-sm font-medium text-slate-600 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-slate-700 rounded-lg transition-colors"
            >
              Cancelar
            </button>
            <button 
              onClick={handleSave}
              disabled={loading || saving}
              className="px-4 py-2 text-sm font-medium text-white bg-teal-600 hover:bg-teal-700 rounded-lg transition-colors shadow-sm disabled:opacity-50"
            >
              {saving ? 'Guardando...' : 'Guardar'}
            </button>
          </div>
        </div>
      </div>
    </div>
    {showConfirm && (
      <ModalConfirmacionGuardar 
        onGuardar={() => { setShowConfirm(false); handleSave(); }}
        onDescartar={() => { setShowConfirm(false); onClose(); }}
        onCancelar={() => setShowConfirm(false)}
      />
    )}
    </>
  );
}
