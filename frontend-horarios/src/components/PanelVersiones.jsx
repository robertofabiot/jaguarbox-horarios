import { X, Copy, Trash2 } from 'lucide-react';
import { useEnums } from '../enums';

// Qué hace cada paso, según el estado al que lleva. Los pasos permitidos los da el backend
// (estadosSiguientes); a Exportada se llega al descargar el Excel, no con un botón.
const STATE_ACTIONS = {
  EN_REVISION: 'Cerrar versión',
  BORRADOR: 'Reabrir',
  APROBADA: 'Marcar aprobada',
  RECHAZADA: 'Marcar rechazada',
};

const NODE_COLORS = {
  BORRADOR: 'bg-amber-400',
  EN_REVISION: 'bg-teal-500',
  EXPORTADA: 'bg-blue-500',
  APROBADA: 'bg-emerald-500',
  RECHAZADA: 'bg-rose-500',
};

const STATUS_CLASSES = {
  BORRADOR: 'bg-amber-100 text-amber-800 border-amber-200',
  EN_REVISION: 'bg-teal-100 text-teal-800 border-teal-200',
  EXPORTADA: 'bg-blue-100 text-blue-800 border-blue-200',
  APROBADA: 'bg-emerald-100 text-emerald-800 border-emerald-200',
  RECHAZADA: 'bg-rose-100 text-rose-800 border-rose-200',
};

export default function PanelVersiones({ isOpen, onClose, versiones, selectedVersionId, onClonarVersion, onUpdateVersion, onChangeState, onDeleteVersion, onSelectVersion, canEdit }) {
  const { etiqueta } = useEnums();
  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-[100] flex justify-end">
      {/* Backdrop */}
      <div
        className="absolute inset-0 bg-slate-900/40 backdrop-blur-sm transition-opacity"
        onClick={onClose}
      ></div>

      {/* Slide-over panel */}
      <div className="relative w-96 bg-white shadow-2xl h-full flex flex-col animate-in slide-in-from-right duration-200">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex justify-between items-center bg-slate-50">
          <h2 className="text-lg font-bold text-slate-800">Historial de Versiones</h2>
          <button
            onClick={onClose}
            aria-label="Cerrar historial de versiones"
            className="text-slate-400 hover:text-slate-600 hover:bg-slate-200 p-2 rounded-full transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Timeline */}
        <div className="flex-1 overflow-y-auto p-6 bg-slate-50/50">
          <div className="relative border-l-2 border-slate-200 ml-3 space-y-8">
            {(versiones || []).map((v) => {
              const isCurrent = v.id === selectedVersionId;
              const steps = canEdit ? (v.estadosSiguientes ?? []).filter(estado => STATE_ACTIONS[estado]) : [];
              const canDelete = canEdit && v.editable && !isCurrent;
              return (
              <div key={v.id} className="relative pl-6">
                {/* Node */}
                <div className={`absolute -left-[9px] top-1.5 w-4 h-4 rounded-full border-2 border-white shadow-sm ${NODE_COLORS[v.estado] ?? 'bg-slate-400'}`}></div>

                <div className={`bg-white border ${isCurrent ? 'border-teal-400 shadow-md ring-1 ring-teal-400' : 'border-slate-200'} rounded-xl p-4 shadow-sm hover:shadow-md hover:border-teal-200 transition-all`}>
                  <div className="flex justify-between items-start mb-2">
                    <h3 className="font-bold text-slate-800 flex items-center">
                      Versión {v.numeroVersion}
                      {isCurrent && <span className="ml-2 text-[10px] bg-teal-100 text-teal-800 px-1.5 py-0.5 rounded font-bold">ACTUAL</span>}
                    </h3>
                    <span className={`text-[10px] font-bold px-2 py-1 rounded-md uppercase tracking-wider border ${STATUS_CLASSES[v.estado] ?? 'bg-slate-100 text-slate-800 border-slate-200'}`}>
                      {etiqueta('estadosVersion', v.estado)}
                    </span>
                  </div>
                  <textarea
                    defaultValue={v.observaciones || ''}
                    readOnly={!canEdit}
                    aria-label={`Observaciones de la versión ${v.numeroVersion}`}
                    onBlur={(e) => {
                      if (canEdit && e.target.value !== (v.observaciones || '')) {
                        onUpdateVersion(v.id, 'observaciones', e.target.value);
                      }
                    }}
                    placeholder="Sin observaciones. Haz clic para editar."
                    className="w-full text-sm text-slate-500 leading-relaxed bg-transparent border border-transparent hover:border-slate-200 focus:border-teal-300 focus:bg-white rounded-md p-1.5 -ml-1.5 outline-none resize-none transition-colors mb-2"
                    rows={2}
                  />

                  {canEdit && v.estado === 'EN_REVISION' && (
                    <p className="text-xs text-slate-500 mb-2">Lista para exportar. Al descargar el Excel pasa a Exportada.</p>
                  )}

                  {(steps.length > 0 || canDelete) && (
                    <div className="flex flex-wrap gap-2 mb-2">
                      {steps.map(estado => (
                        <button
                          key={estado}
                          type="button"
                          onClick={() => onChangeState(v, estado)}
                          className="text-xs font-bold text-slate-700 bg-white border border-slate-200 hover:border-teal-300 hover:bg-teal-50 px-3 py-1.5 rounded-lg transition-colors"
                        >
                          {STATE_ACTIONS[estado]}
                        </button>
                      ))}
                      {canDelete && (
                        <button
                          type="button"
                          onClick={() => onDeleteVersion(v)}
                          className="ml-auto text-xs font-bold text-rose-600 bg-white border border-rose-200 hover:bg-rose-50 px-3 py-1.5 rounded-lg transition-colors flex items-center"
                        >
                          <Trash2 className="w-3.5 h-3.5 mr-1" /> Eliminar
                        </button>
                      )}
                    </div>
                  )}

                  {!isCurrent && (
                    <button
                      onClick={() => onSelectVersion(v.id)}
                      className="text-xs font-bold text-teal-600 hover:text-teal-700 bg-teal-50 hover:bg-teal-100 px-3 py-1.5 rounded-lg transition-colors w-full"
                    >
                      Ver esta versión en el calendario
                    </button>
                  )}
                </div>
              </div>
              );
            })}
          </div>
        </div>

        {/* Bottom Action */}
        {canEdit && <div className="p-6 border-t border-slate-100 bg-white">
          <button
            onClick={onClonarVersion}
            className="w-full py-3 bg-teal-600 text-white rounded-xl hover:bg-teal-700 flex items-center justify-center text-sm font-bold transition-all shadow-md hover:shadow-lg transform hover:-translate-y-px"
          >
            <Copy className="w-4 h-4 mr-2" />
            Crear Nueva Versión (Clonar actual)
          </button>
        </div>}
      </div>
    </div>
  );
}
