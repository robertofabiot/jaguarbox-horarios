import React, { useState, useEffect } from 'react';
import { X, Check, Trash2 } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';

export default function ModalMateria({ isOpen, onClose, initialData, onSave, onDelete }) {
  const [formData, setFormData] = useState({
    codigo: '',
    nombre: '',
    horasSemanales: 1,
    horasTotales: 64,
    nivelAcademico: 1,
    modalidadTentativa: 'PRESENCIAL',
    esIntocable: false,
  });
  const [initialFormData, setInitialFormData] = useState(null);
  const [showConfirm, setShowConfirm] = useState(false);

  useEffect(() => {
    if (initialData && isOpen) {
      setFormData({
        codigo: initialData.codigo || '',
        nombre: initialData.nombre || '',
        horasSemanales: initialData.horasSemanales || 1,
        horasTotales: initialData.horasTotales || 64,
        nivelAcademico: initialData.nivelAcademico || 1,
        modalidadTentativa: initialData.modalidadTentativa || 'PRESENCIAL',
        esIntocable: initialData.esIntocable || false,
      });
      setInitialFormData({
        codigo: initialData.codigo || '',
        nombre: initialData.nombre || '',
        horasSemanales: initialData.horasSemanales || 1,
        horasTotales: initialData.horasTotales || 64,
        nivelAcademico: initialData.nivelAcademico || 1,
        modalidadTentativa: initialData.modalidadTentativa || 'PRESENCIAL',
        esIntocable: initialData.esIntocable || false,
      });
    } else if (isOpen) {
      setFormData({
        codigo: '',
        nombre: '',
        horasSemanales: 1,
        horasTotales: 64,
        nivelAcademico: 1,
        modalidadTentativa: 'PRESENCIAL',
        esIntocable: false,
      });
      setInitialFormData({
        codigo: '',
        nombre: '',
        horasSemanales: 1,
        horasTotales: 64,
        nivelAcademico: 1,
        modalidadTentativa: 'PRESENCIAL',
        esIntocable: false,
      });
    }
  }, [initialData, isOpen]);

  if (!isOpen) return null;

  const handleSave = () => {
    if (onSave) {
      onSave(formData);
    }
  };

  const handleClose = () => {
    const isDirty = initialFormData && JSON.stringify(formData) !== JSON.stringify(initialFormData);
    if (isDirty) {
      setShowConfirm(true);
    } else {
      onClose();
    }
  };

  return (
    <>
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-6">
      <div 
        className="absolute inset-0 bg-slate-900/40 backdrop-blur-sm transition-opacity"
        onClick={handleClose}
      ></div>
      
      <div className="relative bg-white rounded-2xl shadow-2xl w-full max-w-lg overflow-hidden flex flex-col max-h-[90vh] animate-in fade-in zoom-in-95 duration-200">
        
        {/* Header */}
        <div className="px-6 py-4 flex justify-between items-center bg-white border-b border-slate-100">
          <div>
            <h2 className="text-xl font-bold text-slate-800">
              {initialData ? 'Editar Materia' : 'Añadir Materia'}
            </h2>
            <p className="text-xs text-slate-500 mt-1">Configura la información académica</p>
          </div>
          <button onClick={handleClose} className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 p-2 rounded-full transition-colors focus:outline-none focus:ring-2 focus:ring-slate-200">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto flex-1 space-y-6">
          
          <div className="grid grid-cols-2 gap-5">
            {/* Código */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Código</label>
              <input 
                type="text"
                value={formData.codigo}
                onChange={e => setFormData({...formData, codigo: e.target.value.toUpperCase()})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300 uppercase"
                placeholder="Ej. SIS0110"
              />
            </div>

            {/* Nivel Académico */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Nivel Académico (Semestre)</label>
              <input 
                type="number"
                min="1"
                value={formData.nivelAcademico}
                onChange={e => setFormData({...formData, nivelAcademico: parseInt(e.target.value) || 1})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              />
            </div>

            {/* Nombre */}
            <div className="col-span-2">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Nombre de la Materia</label>
              <input 
                type="text"
                value={formData.nombre}
                onChange={e => setFormData({...formData, nombre: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Ej. Cálculo I"
              />
            </div>

            {/* Horas Semanales */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Horas Semanales</label>
              <input 
                type="number"
                min="1"
                value={formData.horasSemanales}
                onChange={e => setFormData({...formData, horasSemanales: parseInt(e.target.value) || 1})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              />
            </div>

            {/* Horas Totales */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Horas Totales (Semestre)</label>
              <input 
                type="number"
                min="1"
                value={formData.horasTotales}
                onChange={e => setFormData({...formData, horasTotales: parseInt(e.target.value) || 1})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              />
            </div>

            {/* Modalidad Tentativa */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Modalidad Tentativa</label>
              <select 
                value={formData.modalidadTentativa}
                onChange={e => setFormData({...formData, modalidadTentativa: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              >
                <option value="PRESENCIAL">PRESENCIAL</option>
                <option value="VIRTUAL">VIRTUAL</option>
                <option value="HIBRIDA">HÍBRIDA</option>
              </select>
            </div>
          </div>

          

        </div>

        {/* Footer */}
        <div className="px-6 py-4 border-t border-slate-100 bg-slate-50 flex justify-between items-center">
          <div className="flex space-x-3">
            <button 
              onClick={handleSave}
              className="px-6 py-2.5 text-sm font-bold text-white bg-teal-600 hover:bg-teal-700 shadow-md hover:shadow-lg rounded-xl transition-all transform hover:-translate-y-px flex items-center"
            >
              <Check className="w-4 h-4 mr-2" />
              Guardar
            </button>
            <button 
              onClick={handleClose}
              className="px-5 py-2.5 text-sm font-bold text-slate-600 hover:text-slate-900 hover:bg-slate-200/50 rounded-xl transition-colors"
            >
              Cancelar
            </button>
          </div>
          {initialData && onDelete && (
            <button 
              onClick={onDelete}
              className="p-2.5 rounded-xl border-2 border-rose-200 text-rose-400 hover:bg-rose-50 hover:border-rose-300 hover:text-rose-500 transition-colors"
              title="Eliminar materia"
            >
              <Trash2 className="w-5 h-5" />
            </button>
          )}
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
