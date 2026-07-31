import React, { useState, useEffect } from 'react';
import { X, Check, Book, Trash2 } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';

export default function ModalCarrera({ isOpen, onClose, initialData, onSave, onDelete }) {
  const [formData, setFormData] = useState({
    nombre: '',
    codigo: '',
    semestre: 1,});
  const [initialFormData, setInitialFormData] = useState(null);
  const [showConfirm, setShowConfirm] = useState(false);

  useEffect(() => {
    if (initialData && isOpen) {
      setFormData({
        nombre: initialData.nombre || '',
        codigo: initialData.codigo || '',
        semestre: initialData.semestre || 1,});
      setInitialFormData({
        nombre: initialData.nombre || '',
        codigo: initialData.codigo || '',
        semestre: initialData.semestre || 1,});
    } else if (isOpen) {
      setFormData({
        nombre: '',
        codigo: '',
        semestre: 1,});
      setInitialFormData({
        nombre: '',
        codigo: '',
        semestre: 1,});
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
              {initialData ? 'Editar Carrera' : 'Nueva Carrera'}
            </h2>
            <p className="text-xs text-slate-500 mt-1">Configura la información básica de la carrera y el semestre</p>
          </div>
          <button onClick={handleClose} className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 p-2 rounded-full transition-colors focus:outline-none focus:ring-2 focus:ring-slate-200">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto flex-1 space-y-5">
          
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            {/* Nombre */}
            <div className="col-span-1 sm:col-span-2">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Nombre de la Carrera</label>
              <input 
                type="text"
                value={formData.nombre}
                onChange={e => setFormData({...formData, nombre: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Ej. Ingeniería de Sistemas - 1er Semestre"
              />
            </div>

            {/* Código */}
            <div className="col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Código</label>
              <input 
                type="text"
                value={formData.codigo}
                onChange={e => setFormData({...formData, codigo: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Ej. ING-SIST-01"
              />
            </div>

            {/* Semestre */}
            <div className="col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Semestre</label>
              <input 
                type="number"
                min="1"
                max="20"
                value={formData.semestre}
                onChange={e => setFormData({...formData, semestre: parseInt(e.target.value) || 1})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Ej. 1"
              />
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
              title="Eliminar carrera"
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
