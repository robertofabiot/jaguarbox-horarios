import React from 'react';
import { AlertTriangle } from 'lucide-react';

export default function ModalConfirmacionGuardar({ onGuardar, onDescartar, onCancelar }) {
  return (
    <div className="fixed inset-0 bg-slate-900/60 dark:bg-slate-900/80 flex items-center justify-center z-[200] backdrop-blur-sm p-4">
      <div className="bg-white dark:bg-slate-800 rounded-xl shadow-2xl w-full max-w-sm flex flex-col overflow-hidden transition-colors border border-slate-200 dark:border-slate-700 animate-in fade-in zoom-in duration-200">
        <div className="p-6">
          <div className="w-12 h-12 bg-amber-100 dark:bg-amber-900/30 rounded-full flex items-center justify-center mb-4 mx-auto">
            <AlertTriangle className="w-6 h-6 text-amber-600 dark:text-amber-400" />
          </div>
          <h2 className="text-xl font-bold text-slate-800 dark:text-slate-100 text-center mb-2">
            ¿Deseas guardar los cambios?
          </h2>
          <p className="text-slate-500 dark:text-slate-400 text-center text-sm">
            Tienes cambios sin guardar que se perderán si sales ahora.
          </p>
        </div>
        
        <div className="p-4 bg-slate-50 dark:bg-slate-800/80 border-t border-slate-100 dark:border-slate-700 flex flex-col gap-2 transition-colors">
          <button 
            onClick={onGuardar}
            className="w-full py-2.5 px-4 bg-teal-600 hover:bg-teal-700 text-white text-sm font-bold rounded-lg transition-colors shadow-sm"
          >
            Guardar cambios
          </button>
          <div className="flex gap-2">
            <button 
              onClick={onDescartar}
              className="flex-1 py-2 px-4 bg-white dark:bg-slate-700 border border-rose-200 dark:border-rose-800/50 hover:bg-rose-50 dark:hover:bg-rose-900/20 text-rose-600 dark:text-rose-400 text-sm font-bold rounded-lg transition-colors"
            >
              Descartar
            </button>
            <button 
              onClick={onCancelar}
              className="flex-1 py-2 px-4 bg-white dark:bg-slate-700 border border-slate-200 dark:border-slate-600 hover:bg-slate-50 dark:hover:bg-slate-600 text-slate-600 dark:text-slate-300 text-sm font-bold rounded-lg transition-colors"
            >
              Cancelar
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
