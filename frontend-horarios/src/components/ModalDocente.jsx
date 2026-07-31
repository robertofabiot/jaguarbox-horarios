import React, { useState, useEffect } from 'react';
import { X, Check, Briefcase, GraduationCap, Trash2 } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';

export default function ModalDocente({ isOpen, onClose, initialData, onSave, onDelete }) {
  const [formData, setFormData] = useState({
    nombres: '',
    apellidos: '',
    correoInstitucional: '',
    telefono: '',
    domicilio: '',
    ultimoGradoAcad: 'LICENCIATURA',
    estadoCivil: 'SOLTERO',
    sexo: 'MASCULINO',
    expDocente: 0,
    expLaboral: 0,});
  const [initialFormData, setInitialFormData] = useState(null);
  const [showConfirm, setShowConfirm] = useState(false);

  useEffect(() => {
    if (initialData && isOpen) {
      setFormData({
        nombres: initialData.nombres || '',
        apellidos: initialData.apellidos || '',
        correoInstitucional: initialData.correoInstitucional || '',
        telefono: initialData.telefono || '',
        domicilio: initialData.domicilio || '',
        ultimoGradoAcad: initialData.ultimoGradoAcad || 'LICENCIATURA',
        estadoCivil: initialData.estadoCivil || 'SOLTERO',
        sexo: initialData.sexo || 'MASCULINO',
        expDocente: initialData.expDocente || 0,
        expLaboral: initialData.expLaboral || 0,
      });
      setInitialFormData({
        nombres: initialData.nombres || '',
        apellidos: initialData.apellidos || '',
        correoInstitucional: initialData.correoInstitucional || '',
        telefono: initialData.telefono || '',
        domicilio: initialData.domicilio || '',
        ultimoGradoAcad: initialData.ultimoGradoAcad || 'LICENCIATURA',
        estadoCivil: initialData.estadoCivil || 'SOLTERO',
        sexo: initialData.sexo || 'MASCULINO',
        expDocente: initialData.expDocente || 0,
        expLaboral: initialData.expLaboral || 0,
      });
    } else if (isOpen) {
      setFormData({
        nombres: '',
        apellidos: '',
        correoInstitucional: '',
        telefono: '',
        domicilio: '',
        ultimoGradoAcad: 'LICENCIATURA',
        estadoCivil: 'SOLTERO',
        sexo: 'MASCULINO',
        expLaboral: 0,
      });
      setInitialFormData({
        nombres: '',
        apellidos: '',
        correoInstitucional: '',
        telefono: '',
        domicilio: '',
        ultimoGradoAcad: 'LICENCIATURA',
        estadoCivil: 'SOLTERO',
        sexo: 'MASCULINO',
        expDocente: 0,
        expLaboral: 0,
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
      
      <div className="relative bg-white rounded-2xl shadow-2xl w-full max-w-2xl overflow-hidden flex flex-col max-h-[90vh] animate-in fade-in zoom-in-95 duration-200">
        
        {/* Header */}
        <div className="px-6 py-4 flex justify-between items-center bg-white border-b border-slate-100">
          <div>
            <h2 className="text-xl font-bold text-slate-800">
              {initialData ? 'Editar Docente' : 'Añadir Docente'}
            </h2>
            <p className="text-xs text-slate-500 mt-1">Ingresa la información personal y profesional</p>
          </div>
          <button onClick={handleClose} className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 p-2 rounded-full transition-colors focus:outline-none focus:ring-2 focus:ring-slate-200">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto flex-1 space-y-6">
          
          <div className="grid grid-cols-2 gap-5">
            {/* Nombres */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Nombres</label>
              <input 
                type="text"
                value={formData.nombres}
                onChange={e => setFormData({...formData, nombres: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Ej. Carlos"
              />
            </div>

            {/* Apellidos */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Apellidos</label>
              <input 
                type="text"
                value={formData.apellidos}
                onChange={e => setFormData({...formData, apellidos: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Ej. Mendoza"
              />
            </div>

            {/* Correo */}
            <div className="col-span-2">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Correo Institucional</label>
              <input 
                type="email"
                value={formData.correoInstitucional}
                onChange={e => setFormData({...formData, correoInstitucional: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="carlos.mendoza@uam.edu"
              />
            </div>

            {/* Teléfono */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Teléfono</label>
              <input 
                type="tel"
                value={formData.telefono}
                onChange={e => setFormData({...formData, telefono: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="+505 8000-0000"
              />
            </div>

            {/* Sexo */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Sexo</label>
              <select 
                value={formData.sexo}
                onChange={e => setFormData({...formData, sexo: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              >
                <option value="MASCULINO">Masculino</option>
                <option value="FEMENINO">Femenino</option>
              </select>
            </div>

            {/* Domicilio */}
            <div className="col-span-2">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Domicilio</label>
              <input 
                type="text"
                value={formData.domicilio}
                onChange={e => setFormData({...formData, domicilio: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="Dirección completa"
              />
            </div>

            {/* Grado Académico */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5 flex items-center">
                <GraduationCap className="w-4 h-4 mr-1.5 text-teal-600" />
                Grado Académico
              </label>
              <select 
                value={formData.ultimoGradoAcad}
                onChange={e => setFormData({...formData, ultimoGradoAcad: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              >
                <option value="LICENCIATURA">Licenciatura</option>
                <option value="INGENIERIA">Ingeniería</option>
                <option value="MAESTRIA">Maestría</option>
                <option value="DOCTORADO">Doctorado</option>
              </select>
            </div>

            {/* Estado Civil */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Estado Civil</label>
              <select 
                value={formData.estadoCivil}
                onChange={e => setFormData({...formData, estadoCivil: e.target.value})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              >
                <option value="SOLTERO">Soltero(a)</option>
                <option value="CASADO">Casado(a)</option>
                <option value="DIVORCIADO">Divorciado(a)</option>
                <option value="VIUDO">Viudo(a)</option>
              </select>
            </div>

            {/* Exp Docente */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5 flex items-center">
                <Briefcase className="w-4 h-4 mr-1.5 text-teal-600" />
                Exp. Docente (años)
              </label>
              <input 
                type="number"
                min="0"
                value={formData.expDocente}
                onChange={e => setFormData({...formData, expDocente: parseInt(e.target.value) || 0})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
              />
            </div>

            {/* Exp Laboral */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Exp. Laboral (años)</label>
              <input 
                type="number"
                min="0"
                value={formData.expLaboral}
                onChange={e => setFormData({...formData, expLaboral: parseInt(e.target.value) || 0})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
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
              title="Eliminar docente"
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
