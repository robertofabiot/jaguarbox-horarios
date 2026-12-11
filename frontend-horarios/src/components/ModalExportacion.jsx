import { apiRequest } from '../api';
import { useState, useEffect } from 'react';
import { X, Download, AlertTriangle } from 'lucide-react';

const ERROR_DE_CONSULTA = { codigo: 'CONSULTA', mensaje: 'No se pudo validar el horario. Intenta de nuevo.' };

function soloErrores(mensajes) {
  return (mensajes ?? []).filter(mensaje => mensaje.severidad === 'ERROR');
}

export default function ModalExportacion({ isOpen, onClose, version, carreras, initialCarreraId, onExportSuccess, onCloseVersion }) {
  const versionId = version?.id;
  const [carreraId, setSelectedCarreraId] = useState(initialCarreraId ?? '');
  const selectedCarreraId = carreras.some(carrera => carrera.id === carreraId) ? carreraId : carreras[0]?.id ?? '';
  const [validation, setValidation] = useState(null);
  const [downloading, setDownloading] = useState(false);
  const [closing, setClosing] = useState(false);
  // El estado entra en la clave: al cerrar la versión desde aquí, se vuelve a validar.
  const validationKey = isOpen && versionId && selectedCarreraId ? `${versionId}/${version.estado}/${selectedCarreraId}` : null;
  const loading = Boolean(validationKey && validation?.key !== validationKey);
  const errores = loading ? [] : validation?.errors ?? [];

  // Las reglas las aplica el backend: el mismo validador bloquea la descarga con un 409.
  useEffect(() => {
    if (!validationKey) return;
    const controller = new AbortController();
    apiRequest(`/api/exportaciones/${versionId}/validacion?carreraId=${selectedCarreraId}`, { signal: controller.signal })
      .then(response => {
        if (!response.ok) throw new Error();
        return response.json();
      })
      .then(resultado => {
        if (!controller.signal.aborted) setValidation({ key: validationKey, errors: soloErrores(resultado.mensajes) });
      })
      .catch(() => {
        if (!controller.signal.aborted) setValidation({ key: validationKey, errors: [ERROR_DE_CONSULTA] });
      });
    return () => controller.abort();
  }, [validationKey, versionId, selectedCarreraId]);

  if (!isOpen) return null;

  // Un borrador no se exporta: hay que cerrarlo antes, y desde entonces ya no se edita.
  const isDraft = !loading && errores.some(error => error.codigo === 'VERSION_EN_BORRADOR');

  const handleCloseVersion = async () => {
    setClosing(true);
    try {
      await onCloseVersion?.();
    } finally {
      setClosing(false);
    }
  };

  const handleDownload = async () => {
    if (!versionId || !selectedCarreraId || downloading) return;
    setDownloading(true);
    try {
      const response = await apiRequest(`/api/exportaciones/${versionId}/archivo?carreraId=${selectedCarreraId}`);
      if (response.status === 409) {
        // Algo cambió desde la validación: mostrar los problemas que encontró el backend.
        const errors = soloErrores(await response.json().catch(() => []));
        setValidation({ key: validationKey, errors: errors.length ? errors : [ERROR_DE_CONSULTA] });
        return;
      }
      if (!response.ok) {
        if (response.status !== 401) alert(response.status === 403 ? 'No tienes permiso para exportar este horario.' : 'No se pudo descargar el horario.');
        return;
      }

      const file = await response.blob();
      const url = URL.createObjectURL(file);
      const link = document.createElement('a');
      link.href = url;
      link.download = `Horario-${versionId}.xlsx`;
      document.body.append(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      onClose();
      await onExportSuccess?.();
    } catch (error) {
      if (error.name !== 'AbortError') alert('Error de red al descargar el horario.');
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-6">
      <div 
        className="absolute inset-0 bg-slate-900/40 backdrop-blur-sm transition-opacity"
        onClick={onClose}
      ></div>
      
      <div className="relative bg-white rounded-2xl shadow-2xl w-full max-w-lg overflow-hidden flex flex-col max-h-[90vh] animate-in fade-in zoom-in-95 duration-200">
        
        {/* Header */}
        <div className="px-6 py-4 flex justify-between items-center bg-slate-50 border-b border-slate-100">
          <div>
            <h2 className="text-xl font-bold text-slate-800 flex items-center">
              Exportar Horario a Excel (Sala Docente)
            </h2>
          </div>
          <button onClick={onClose} className="text-slate-400 hover:text-slate-600 hover:bg-slate-200 p-2 rounded-full transition-colors focus:outline-none">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto flex-1">
          <div className="mb-6">
            <label className="block text-sm font-bold text-slate-700 mb-2">Selecciona la Carrera a Exportar:</label>
            <select 
              className="w-full bg-slate-50 border border-slate-200 text-slate-700 rounded-xl px-4 py-2.5 focus:outline-none focus:ring-2 focus:ring-teal-500/20 focus:border-teal-500 transition-colors cursor-pointer"
              value={selectedCarreraId}
              onChange={(e) => setSelectedCarreraId(e.target.value)}
            >
              {carreras && carreras.map(c => (
                <option key={c.id} value={c.id}>{c.nombre} - {c.semestre} Semestre</option>
              ))}
            </select>
          </div>

          {loading ? (
            <div className="text-center py-4 text-slate-500">Comprobando asignaciones...</div>
          ) : errores.length > 0 ? (
            <>
              <div className="bg-rose-50 border border-rose-200 rounded-xl p-4 mb-5 flex items-start">
                <AlertTriangle className="w-5 h-5 text-rose-600 mr-3 shrink-0 mt-0.5" />
                <div>
                  <h3 className="text-sm font-bold text-rose-800 mb-1">Exportación Bloqueada</h3>
                  <p className="text-sm text-rose-700/80 leading-relaxed">
                    No se puede exportar el horario debido a las siguientes inconsistencias:
                  </p>
                </div>
              </div>

              <div className="max-h-60 overflow-y-auto border border-slate-200 rounded-xl bg-slate-50 p-2 space-y-2">
                {errores.map((error, index) => (
                  <div key={`${error.codigo}-${index}`} className="bg-white p-3 rounded-lg border border-slate-100 shadow-sm">
                    <span className="text-sm text-rose-700 font-medium">{error.mensaje}</span>
                  </div>
                ))}
              </div>
              {isDraft ? (
                <div className="mt-6 flex flex-col items-center gap-3">
                  <button
                    type="button"
                    onClick={handleCloseVersion}
                    disabled={closing}
                    className="px-5 py-2.5 text-sm font-bold text-white bg-teal-600 hover:bg-teal-700 rounded-xl shadow-sm transition-colors disabled:opacity-50"
                  >
                    {closing ? 'Cerrando…' : `Cerrar la versión ${version.numeroVersion}`}
                  </button>
                  {errores.length > 1 && (
                    <p className="text-sm text-slate-600 font-medium text-center">
                      Corrige también las demás inconsistencias antes de exportar.
                    </p>
                  )}
                </div>
              ) : (
                <p className="text-sm text-slate-600 font-medium mt-6 text-center">
                  Debes corregir todas las inconsistencias antes de exportar el horario.
                </p>
              )}
            </>
          ) : (
            <div className="bg-teal-50 border border-teal-200 rounded-xl p-4 flex flex-col items-center justify-center text-center text-teal-800">
              <span className="font-bold">Todo listo. No se encontraron inconsistencias en la carrera seleccionada.</span>
              {version?.estado === 'EN_REVISION' && (
                <span className="text-sm mt-1">Al descargar, la versión {version.numeroVersion} pasará a Exportada.</span>
              )}
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="px-6 py-4 border-t border-slate-100 bg-slate-50 flex justify-end space-x-3">
          <button 
            onClick={onClose}
            className="px-5 py-2.5 text-sm font-bold text-slate-600 hover:text-slate-900 hover:bg-slate-200/50 rounded-xl transition-colors"
          >
            Cancelar
          </button>
          <button 
            onClick={handleDownload}
            className={`px-6 py-2.5 text-sm font-bold text-white shadow-md rounded-xl transition-all flex items-center ${
              (!selectedCarreraId || errores.length > 0 || loading || downloading)
              ? 'bg-slate-300 cursor-not-allowed shadow-none' 
              : 'bg-teal-600 hover:bg-teal-700 hover:shadow-lg transform hover:-translate-y-px'
            }`}
            disabled={!selectedCarreraId || errores.length > 0 || loading || downloading}
          >
            <Download className="w-4 h-4 mr-2" />
            {downloading ? 'Descargando…' : 'Confirmar y Descargar'}
          </button>
        </div>

      </div>
    </div>
  );
}
