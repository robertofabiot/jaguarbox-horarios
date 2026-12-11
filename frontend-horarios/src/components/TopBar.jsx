import { apiRequest } from '../api';
import { useRef, useState, useEffect } from 'react';
import { Download, Layers, Upload, Bell, Settings, ChevronDown, LogOut, Users } from 'lucide-react';
import ModalConfiguracion from './ModalConfiguracion';
import ModalCuentas from './ModalCuentas';

export default function TopBar({ currentVersion, onOpenVersiones, onExportar, carreras, selectedCarreraId, onCarreraChange, onImportSuccess, canSchedule, canEdit, isAdmin, onPeriodsChanged, onDocentesChanged, onLogout }) {
  const fileInputRef = useRef(null);
  const [notifications, setNotifications] = useState([]);
  const [showNotifications, setShowNotifications] = useState(false);
  const [showConfig, setShowConfig] = useState(false);
  const [showCuentas, setShowCuentas] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    async function fetchNotifications() {
      try {
        const response = await apiRequest('/api/notificaciones', { signal: controller.signal });
        if (response.ok) setNotifications(await response.json());
      } catch (error) {
        if (error.name !== 'AbortError') console.error('No se pudieron cargar las notificaciones.');
      }
    }
    fetchNotifications();
    return () => controller.abort();
  }, []);

  const unreadCount = notifications.filter(n => !n.leida).length;

  const markAsRead = async (id) => {
    try {
      const response = await apiRequest(`/api/notificaciones/${id}/leer`, { method: 'PUT' });
      if (response.ok) setNotifications(current => current.map(n => n.id === id ? { ...n, leida: true } : n));
    } catch {
      console.error('No se pudo actualizar la notificación.');
    }
  };

  const handleImport = async (event) => {
    const file = event.target.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append('archivo', file);

    try {
      const response = await apiRequest('/api/exportaciones/importar-revision', {
        method: 'POST',
        body: formData,
      });

      if (response.ok) {
        alert('Revisión importada exitosamente. Se han actualizado los estados de las clases.');
        await onImportSuccess();
      } else if (response.status !== 401) {
        // Por ejemplo, una revisión de una versión que ya no está exportada.
        const body = await response.json().catch(() => null);
        const reasons = (Array.isArray(body) ? body.map(item => item.mensaje) : body?.detalles ?? []).filter(Boolean);
        alert(reasons.length ? `No se pudo importar la revisión:\n${reasons.join('\n')}` : 'Error al importar la revisión.');
      }
    } catch {
      alert('Error de red al importar.');
    } finally {
      // Limpiar input
      event.target.value = null;
    }
  };
  const selectedCarrera = carreras.find(carrera => carrera.id === selectedCarreraId);
  const carreraMenu = useRef(null);

  return (
    <header className="relative z-30 flex shrink-0 flex-wrap items-center gap-x-3 gap-y-2 border-b border-gray-200 bg-white px-4 py-2.5 shadow-sm sm:min-h-14">
      <div className="mr-2 flex items-center gap-2.5">
        <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#009ca9] text-white shadow-sm"><Layers size={15} /></span>
        <span className="text-base font-bold tracking-tight">JaguarBox</span>
      </div>
      <div className="h-6 w-px bg-gray-200" />
      <details ref={carreraMenu} className="relative" onBlur={event => {
        if (!event.currentTarget.contains(event.relatedTarget)) event.currentTarget.open = false;
      }} onKeyDown={event => {
        if (event.key === 'Escape') {
          event.currentTarget.open = false;
          event.currentTarget.querySelector('summary').focus();
        }
      }}>
        <summary className="flex cursor-pointer items-center gap-2 rounded-lg border border-[#009ca9]/25 bg-[#e8f6f7] px-3 py-1.5 text-xs">
          <span className="font-mono font-semibold text-[#009ca9]">{selectedCarrera?.codigo || 'Carreras'}</span>
          {selectedCarrera && <span className="text-gray-500">· {Math.ceil(selectedCarrera.semestre / 2)}° año</span>}
          <ChevronDown size={13} className="text-gray-400" />
        </summary>
        <div className="schedule-dropdown max-h-72 overflow-y-auto p-1.5">
          {carreras.map(carrera => (
            <button className="schedule-option flex-col items-start" key={carrera.id} type="button" onClick={() => {
              onCarreraChange(carrera.id);
              carreraMenu.current.open = false;
              carreraMenu.current.querySelector('summary').focus();
            }}>
              <span className="font-mono font-bold text-[#009ca9]">{carrera.codigo}</span>
              <span>{carrera.nombre} · {Math.ceil(carrera.semestre / 2)}° año · Nivel {carrera.semestre}</span>
            </button>
          ))}
          {carreras.length === 0 && <p className="px-3 py-2 text-xs text-gray-500">Sin carreras disponibles</p>}
        </div>
      </details>

      <div className="ml-auto flex flex-wrap items-center gap-1.5 sm:gap-2.5">
        {/* Notificaciones */}
        <div className="relative">
          <button aria-label="Notificaciones" aria-expanded={showNotifications} onClick={() => setShowNotifications(!showNotifications)} className="p-2 text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-full transition-colors relative flex items-center justify-center">
            <Bell className="w-5 h-5" />
            {unreadCount > 0 && (
              <span className="absolute top-1.5 right-1.5 w-2 h-2 bg-red-500 rounded-full shadow-sm ring-2 ring-white dark:ring-slate-900"></span>
            )}
          </button>
          
          {showNotifications && (
            <div className="absolute right-0 mt-2 w-80 bg-white dark:bg-slate-800 rounded-xl shadow-xl border border-slate-200 dark:border-slate-700 z-50 overflow-hidden flex flex-col">
              <div className="px-4 py-3 border-b border-slate-100 dark:border-slate-700 bg-slate-50/80 dark:bg-slate-800/80 flex justify-between items-center backdrop-blur-sm">
                <h3 className="font-bold text-slate-800 dark:text-slate-100">Notificaciones</h3>
                {unreadCount > 0 && (
                  <span className="text-[10px] font-bold bg-teal-100 text-teal-800 px-2 py-0.5 rounded-full">{unreadCount} nuevas</span>
                )}
              </div>
              <div className="max-h-[300px] overflow-y-auto">
                {notifications.length === 0 ? (
                  <p className="p-6 text-center text-sm text-slate-500 dark:text-slate-400 font-medium">No hay notificaciones</p>
                ) : (
                  notifications.map(n => (
                    <div key={n.id} onClick={() => !n.leida && markAsRead(n.id)} className={`p-4 border-b border-slate-50 dark:border-slate-700/50 text-sm transition-colors ${n.leida ? 'opacity-70 bg-white dark:bg-slate-800' : 'bg-blue-50/30 dark:bg-blue-900/20 cursor-pointer hover:bg-blue-50/50 dark:hover:bg-blue-900/40'}`}>
                      <p className={`text-slate-700 dark:text-slate-200 leading-snug ${!n.leida ? 'font-semibold' : 'font-medium'}`}>{n.mensaje}</p>
                      <p className="text-[10px] font-bold text-slate-400 dark:text-slate-500 mt-2 uppercase tracking-wide">{new Date(n.fechaCreacion).toLocaleString()}</p>
                    </div>
                  ))
                )}
              </div>
            </div>
          )}
        </div>

        {/* Configuración */}
        {canEdit && <button aria-label="Configuración" onClick={() => setShowConfig(true)} className="p-2 text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-full transition-colors mr-2">
          <Settings className="w-5 h-5" />
        </button>}

        <div className="w-px h-6 bg-slate-200 dark:bg-slate-700 mx-1"></div>

        <button onClick={onOpenVersiones} className="schedule-action" title={currentVersion ? `Versión ${currentVersion.numeroVersion}` : undefined}>
          <Layers size={13} /> Versiones
        </button>

        {isAdmin && (
          <button type="button" aria-label="Cuentas" onClick={() => setShowCuentas(true)} className="schedule-action">
            <Users size={13} /> Cuentas
          </button>
        )}

        {canSchedule && (
          <>
        <input 
          type="file" 
          accept=".xlsx, .xls"
          ref={fileInputRef} 
          onChange={handleImport} 
          className="hidden" 
        />
        
        <button 
          onClick={() => fileInputRef.current.click()}
          className="schedule-action schedule-primary"
          title="Importar Excel con las revisiones de Sala Docente"
        >
          <Upload size={13} />
          Importar
        </button>

        <button 
          onClick={onExportar}
          className="schedule-action schedule-primary"
        >
          <Download size={13} />
          Exportar
        </button>
          </>
        )}
        <button type="button" className="schedule-action hover:text-[#d32f2f]" onClick={onLogout}>
          <LogOut size={13} /> Salir
        </button>
      </div>

      {showCuentas && <ModalCuentas onClose={() => setShowCuentas(false)} />}
      {showConfig && <ModalConfiguracion isAdmin={isAdmin} onPeriodsChanged={onPeriodsChanged} onDocentesChanged={onDocentesChanged} onClose={() => setShowConfig(false)} />}
    </header>
  );
}
