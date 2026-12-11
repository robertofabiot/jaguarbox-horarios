import { apiRequest } from '../api';
import { useState, useEffect } from 'react';
import { X, Settings } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';

export default function ModalConfiguracion({ onClose }) {
  const [config, setConfig] = useState({
    diasAlertaEnviado: 3,
    periodoAcademico: 'II SEM 2026',
    fechaInicio: '09/03/2026',
    fechaFin: '12/07/2026'
  });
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
        setConfig(data);
        setInitialConfig(data);
        setLoading(false);
      })
      .catch(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, []);

  const handleSave = async () => {
    setSaving(true);
    try {
      const response = await apiRequest('/api/configuracion', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(config)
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
    const isDirty = initialConfig && JSON.stringify(config) !== JSON.stringify(initialConfig);
    if (isDirty) {
      setShowConfirm(true);
    } else {
      onClose();
    }
  };

  return (
    <>
    <div className="fixed inset-0 bg-slate-900/50 dark:bg-slate-900/80 flex items-center justify-center z-[100] backdrop-blur-sm p-4">
      <div className="bg-white dark:bg-slate-800 rounded-xl shadow-2xl w-full max-w-sm flex flex-col overflow-hidden transition-colors">
        <div className="flex justify-between items-center p-5 border-b border-slate-100 dark:border-slate-700 bg-slate-50 dark:bg-slate-800/80 transition-colors">
          <div className="flex items-center gap-2 text-slate-700 dark:text-slate-200">
            <Settings className="w-5 h-5" />
            <h2 className="text-lg font-bold">Configuración</h2>
          </div>
          <button onClick={handleClose} className="p-1 hover:bg-slate-200 dark:hover:bg-slate-700 rounded-full text-slate-400 dark:text-slate-400 transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>
        
        <div className="p-6">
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
              
              {/* Sección Exportación */}
              <div>
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100 mb-3 flex items-center gap-2 border-b border-slate-100 dark:border-slate-700 pb-2">
                  Opciones de Exportación (Excel)
                </h3>
                
                <div className="space-y-3">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Período Académico</label>
                    <input 
                      type="text" 
                      value={config.periodoAcademico}
                      onChange={(e) => setConfig({...config, periodoAcademico: e.target.value})}
                      className="w-full px-3 py-2 border border-slate-200 dark:border-slate-600 dark:bg-slate-700 dark:text-white rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-500 text-sm text-slate-700 transition-colors"
                      placeholder="Ej. II SEM 2026"
                    />
                  </div>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Fecha de Inicio</label>
                      <input 
                        type="text" 
                        value={config.fechaInicio}
                        onChange={(e) => setConfig({...config, fechaInicio: e.target.value})}
                        className="w-full px-3 py-2 border border-slate-200 dark:border-slate-600 dark:bg-slate-700 dark:text-white rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-500 text-sm text-slate-700 transition-colors"
                        placeholder="Ej. 09/03/2026"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">Fecha de Fin</label>
                      <input 
                        type="text" 
                        value={config.fechaFin}
                        onChange={(e) => setConfig({...config, fechaFin: e.target.value})}
                        className="w-full px-3 py-2 border border-slate-200 dark:border-slate-600 dark:bg-slate-700 dark:text-white rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-500 text-sm text-slate-700 transition-colors"
                        placeholder="Ej. 12/07/2026"
                      />
                    </div>
                  </div>
                </div>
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
