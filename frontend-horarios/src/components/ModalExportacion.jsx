import React, { useState, useEffect } from 'react';
import { X, Download, AlertTriangle } from 'lucide-react';

export default function ModalExportacion({ isOpen, onClose, versionId, carreras, onExportSuccess }) {
  const [selectedCarreraId, setSelectedCarreraId] = useState('');
  const [errores, setErrores] = useState([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (carreras && carreras.length > 0 && !selectedCarreraId) {
      setSelectedCarreraId(carreras[0].id);
    }
  }, [carreras, selectedCarreraId]);

  useEffect(() => {
    const checkInconsistencias = async () => {
      if (!isOpen || !versionId || !selectedCarreraId) return;
      setLoading(true);
      try {
        const [res, configRes] = await Promise.all([
          fetch(`http://localhost:8080/api/clases-programadas?horarioVersionId=${versionId}&carreraId=${selectedCarreraId}`),
          fetch('http://localhost:8080/api/configuracion')
        ]);
        
        if (res.ok && configRes.ok) {
          const clases = await res.json();
          const config = await configRes.json();
          let nuevosErrores = [];
          
          if (!config.periodoAcademico?.trim() || !config.fechaInicio?.trim() || !config.fechaFin?.trim()) {
            nuevosErrores.push({
              id: 'config_faltante',
              materia: 'Ajustes del Sistema (Configuración)',
              detalle: 'Faltan opciones de exportación. Ve al panel de Configuración (⚙️) y completa el Periodo Académico y las Fechas.'
            });
          }
          
          const sinDocente = clases.filter(c => !c.docente);
          if (sinDocente.length > 0) {
            nuevosErrores.push(...sinDocente.map(c => ({
              id: c.id + '_docente',
              materia: c.materia.nombre,
              detalle: `Grupo ${c.numeroGrupo} no tiene docente asignado.`
            })));
          }

          const grupos = {};
          clases.forEach(c => {
            const key = `${c.materia.id}-${c.numeroGrupo}`;
            if (!grupos[key]) {
              grupos[key] = {
                materiaNombre: c.materia.nombre,
                numeroGrupo: c.numeroGrupo,
                horasRequeridas: c.materia.horasSemanales,
                minutosProgramados: 0
              };
            }
            c.sesiones.forEach(s => {
              const parseTime = (timeStr) => {
                const [h, m] = timeStr.split(':').map(Number);
                return h * 60 + m;
              };
              grupos[key].minutosProgramados += parseTime(s.horaFin) - parseTime(s.horaInicio);
            });
          });

          for (const key in grupos) {
            const g = grupos[key];
            const horasProgramadas = g.minutosProgramados / 60;
            if (horasProgramadas < g.horasRequeridas) {
              nuevosErrores.push({
                id: key + '_horas',
                materia: g.materiaNombre,
                detalle: `Grupo ${g.numeroGrupo} tiene faltante de horas (Requeridas: ${g.horasRequeridas}, Programadas: ${horasProgramadas}).`
              });
            }
          }

          setErrores(nuevosErrores);
        }
      } catch (e) {
        console.error("Error validando clases para exportación:", e);
      } finally {
        setLoading(false);
      }
    };
    checkInconsistencias();
  }, [isOpen, versionId, selectedCarreraId]);

  if (!isOpen) return null;

  const handleDownload = () => {
    if (versionId && selectedCarreraId) {
      window.location.href = `http://localhost:8080/api/exportaciones/${versionId}/archivo?carreraId=${selectedCarreraId}`;
      
      // Dar un par de segundos para que el backend procese la actualización de estados a ENVIADO
      // y luego refrescamos la interfaz del frontend
      if (onExportSuccess) {
        setTimeout(() => {
          onExportSuccess();
        }, 1500);
      }
    }
    onClose();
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
                {errores.map(error => (
                  <div key={error.id} className="bg-white p-3 rounded-lg border border-slate-100 shadow-sm flex flex-col">
                    <span className="font-bold text-slate-700 text-sm">{error.materia}</span>
                    <span className="text-xs text-rose-600 font-medium mt-1">{error.detalle}</span>
                  </div>
                ))}
              </div>
              <p className="text-sm text-slate-600 font-medium mt-6 text-center">
                Debes corregir todas las inconsistencias antes de exportar el horario.
              </p>
            </>
          ) : (
            <div className="bg-teal-50 border border-teal-200 rounded-xl p-4 flex items-center justify-center text-teal-800">
              <span className="font-bold">Todo listo. No se encontraron inconsistencias en la carrera seleccionada.</span>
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
              (!selectedCarreraId || errores.length > 0 || loading) 
              ? 'bg-slate-300 cursor-not-allowed shadow-none' 
              : 'bg-teal-600 hover:bg-teal-700 hover:shadow-lg transform hover:-translate-y-px'
            }`}
            disabled={!selectedCarreraId || errores.length > 0 || loading}
          >
            <Download className="w-4 h-4 mr-2" />
            Confirmar y Descargar
          </button>
        </div>

      </div>
    </div>
  );
}
