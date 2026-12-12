import { useCallback, useEffect, useState } from 'react';
import { X, Check, Briefcase, GraduationCap, Trash2 } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';
import { useEnums } from '../enums';
import { apiRequest } from '../api';
import { cedulaLegible } from '../cedula';

const FIELD = 'w-full bg-slate-50 border border-slate-200 rounded-xl px-3 py-2 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300';

function emptyBlock(dia) {
  return { diaSemana: dia ?? '', horaInicio: '', horaFin: '', carreraOrigen: '', observacion: '' };
}

// Los motivos que da el backend: una lista de mensajes (409) o los detalles de un ErrorResponse (400).
async function errorMessages(response) {
  const body = await response.json().catch(() => null);
  const messages = Array.isArray(body) ? body.map(item => item.mensaje) : body?.detalles ?? [];
  return messages.filter(Boolean);
}

// Cada bloqueo se guarda al momento, aparte del botón Guardar del docente.
function Disponibilidad({ docenteId }) {
  const { opciones, etiqueta } = useEnums();
  const [bloqueos, setBloqueos] = useState([]);
  const [form, setForm] = useState(() => emptyBlock(opciones('diasSemana')[0]?.valor));
  const [editingId, setEditingId] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    apiRequest(`/api/bloqueos-docente-externo?docenteId=${docenteId}`, { signal: controller.signal })
      .then(response => response.ok ? response.json() : [])
      .then(data => { if (!controller.signal.aborted) setBloqueos(data); })
      .catch(() => {});
    return () => controller.abort();
  }, [docenteId, reloadKey]);

  const reload = useCallback(() => setReloadKey(current => current + 1), []);

  function resetForm() {
    setEditingId(null);
    setForm(emptyBlock(opciones('diasSemana')[0]?.valor));
  }

  function startEditing(bloqueo) {
    setError('');
    setEditingId(bloqueo.id);
    setForm({
      diaSemana: bloqueo.diaSemana,
      horaInicio: bloqueo.horaInicio.slice(0, 5),
      horaFin: bloqueo.horaFin.slice(0, 5),
      carreraOrigen: bloqueo.carreraOrigen ?? '',
      observacion: bloqueo.observacion ?? '',
    });
  }

  async function send(path, method, body) {
    setError('');
    setBusy(true);
    try {
      const response = await apiRequest(path, {
        method,
        headers: body ? { 'Content-Type': 'application/json' } : undefined,
        body: body ? JSON.stringify(body) : undefined,
      });
      if (response.ok) return true;
      if (response.status !== 401) setError((await errorMessages(response)).join(' ') || 'No se pudo guardar el bloqueo.');
    } catch (requestError) {
      if (requestError.name !== 'AbortError') setError('Error de red al guardar el bloqueo.');
    } finally {
      setBusy(false);
    }
    return false;
  }

  async function save() {
    // Se revisa aquí para no mostrar los mensajes técnicos de la validación del backend.
    if (!form.horaInicio || !form.horaFin) {
      setError('Indica la hora de inicio y la hora de fin.');
      return;
    }
    if (form.horaInicio >= form.horaFin) {
      setError('La hora de inicio debe ser anterior a la hora de fin.');
      return;
    }
    const ok = await send(
      editingId ? `/api/bloqueos-docente-externo/${editingId}` : '/api/bloqueos-docente-externo',
      editingId ? 'PUT' : 'POST',
      {
        docenteId,
        diaSemana: form.diaSemana,
        horaInicio: form.horaInicio,
        horaFin: form.horaFin,
        carreraOrigen: form.carreraOrigen || null,
        observacion: form.observacion || null,
      },
    );
    if (ok) {
      resetForm();
      reload();
    }
  }

  async function remove(bloqueo) {
    if (!window.confirm('¿Borrar este bloqueo?')) return;
    if (await send(`/api/bloqueos-docente-externo/${bloqueo.id}`, 'DELETE')) {
      if (editingId === bloqueo.id) resetForm();
      reload();
    }
  }

  return (
    <section aria-labelledby="disponibilidad-titulo" className="space-y-3 border-t border-slate-100 pt-5">
      <h3 id="disponibilidad-titulo" className="text-sm font-bold text-slate-800">Disponibilidad</h3>
      <p className="text-xs text-slate-500">Horas en las que el docente no puede dar clases aquí, por ejemplo porque da clases en otra carrera.</p>
      {bloqueos.length === 0 && <p className="text-xs text-slate-500">Sin bloqueos registrados.</p>}
      <ul className="space-y-2">
        {bloqueos.map(bloqueo => (
          <li key={bloqueo.id} className="flex items-start justify-between gap-3 rounded-xl border border-slate-200 px-3 py-2">
            <div className="min-w-0">
              <p className="text-sm font-semibold text-slate-700">
                {etiqueta('diasSemana', bloqueo.diaSemana)} {bloqueo.horaInicio.slice(0, 5)}–{bloqueo.horaFin.slice(0, 5)}
              </p>
              {(bloqueo.carreraOrigen || bloqueo.observacion) && (
                <p className="text-xs text-gray-500">{[bloqueo.carreraOrigen, bloqueo.observacion].filter(Boolean).join(' · ')}</p>
              )}
            </div>
            <div className="flex shrink-0 gap-3">
              <button type="button" onClick={() => startEditing(bloqueo)} className="text-xs font-bold text-teal-600 hover:underline">Editar</button>
              <button type="button" disabled={busy} onClick={() => remove(bloqueo)} className="text-xs font-bold text-rose-600 hover:underline disabled:opacity-50">Borrar</button>
            </div>
          </li>
        ))}
      </ul>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <label className="text-xs font-semibold text-slate-700">
          Día
          <select value={form.diaSemana} onChange={e => setForm({ ...form, diaSemana: e.target.value })} className={`${FIELD} mt-1`}>
            {opciones('diasSemana').map(dia => <option key={dia.valor} value={dia.valor}>{dia.etiqueta}</option>)}
          </select>
        </label>
        <label className="text-xs font-semibold text-slate-700">
          Hora de inicio
          <input type="time" value={form.horaInicio} onChange={e => setForm({ ...form, horaInicio: e.target.value })} className={`${FIELD} mt-1`} />
        </label>
        <label className="text-xs font-semibold text-slate-700">
          Hora de fin
          <input type="time" value={form.horaFin} onChange={e => setForm({ ...form, horaFin: e.target.value })} className={`${FIELD} mt-1`} />
        </label>
        <label className="col-span-2 text-xs font-semibold text-slate-700 sm:col-span-1">
          Carrera de origen
          <input type="text" maxLength={100} value={form.carreraOrigen} onChange={e => setForm({ ...form, carreraOrigen: e.target.value })} className={`${FIELD} mt-1`} />
        </label>
        <label className="col-span-2 text-xs font-semibold text-slate-700 sm:col-span-4">
          Observación
          <input type="text" maxLength={255} value={form.observacion} onChange={e => setForm({ ...form, observacion: e.target.value })} className={`${FIELD} mt-1`} />
        </label>
      </div>
      <div className="flex gap-2">
        <button type="button" disabled={busy} onClick={save} className="schedule-action schedule-primary disabled:opacity-50">
          {editingId ? 'Guardar cambios' : 'Agregar bloqueo'}
        </button>
        {editingId && <button type="button" onClick={() => { setError(''); resetForm(); }} className="schedule-action">Cancelar edición</button>}
      </div>
      {error && <p role="alert" className="text-xs font-medium text-rose-600">{error}</p>}
    </section>
  );
}

// El administrador saca o devuelve al docente del semestre. Se guarda al momento.
function DisponibleEnElPeriodo({ docenteId, periodo, onChange }) {
  const [disponible, setDisponible] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    apiRequest(`/api/docentes/activos?periodoId=${periodo.id}`, { signal: controller.signal })
      .then(response => response.ok ? response.json() : null)
      .then(lista => { if (lista && !controller.signal.aborted) setDisponible(lista.some(docente => docente.id === docenteId)); })
      .catch(() => {});
    return () => controller.abort();
  }, [docenteId, periodo.id]);

  async function change(nuevo) {
    const anterior = disponible;
    setError('');
    setDisponible(nuevo);
    setBusy(true);
    try {
      const response = await apiRequest(`/api/periodos-academicos/${periodo.id}/docentes/${docenteId}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ disponible: nuevo }),
      });
      if (response.ok) {
        onChange?.();
      } else {
        setDisponible(anterior);
        if (response.status !== 401) setError((await errorMessages(response)).join(' ') || 'No se pudo cambiar la disponibilidad.');
      }
    } catch (requestError) {
      setDisponible(anterior);
      if (requestError.name !== 'AbortError') setError('Error de red al cambiar la disponibilidad.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-2 border-t border-slate-100 pt-5">
      <label className="flex items-center gap-2 text-sm font-semibold text-slate-700">
        <input type="checkbox" checked={disponible ?? false} disabled={disponible === null || busy}
          onChange={event => change(event.target.checked)} />
        En la lista de docentes de {periodo.nombre}
      </label>
      {error && <p role="alert" className="text-xs font-medium text-rose-600">{error}</p>}
    </div>
  );
}

export default function ModalDocente({ isOpen, ...props }) {
  return isOpen ? <FormularioDocente {...props} /> : null;
}

function FormularioDocente({ onClose, initialData, onSave, onDelete, periodo, isAdmin, onDisponibilidadChange }) {
  const { opciones } = useEnums();
  const [initialFormData] = useState(() => ({
    nombres: initialData?.nombres || '',
    apellidos: initialData?.apellidos || '',
    correoInstitucional: initialData?.correoInstitucional || '',
    cedula: cedulaLegible(initialData?.cedula),
    telefono: initialData?.telefono || '',
    domicilio: initialData?.domicilio || '',
    ultimoGradoAcad: initialData?.ultimoGradoAcad || opciones('gradosAcademicos')[0]?.valor,
    estadoCivil: initialData?.estadoCivil || opciones('estadosCiviles')[0]?.valor,
    sexo: initialData?.sexo || opciones('sexos')[0]?.valor,
    expDocente: initialData?.expDocente || 0,
    expLaboral: initialData?.expLaboral || 0,
  }));
  const [formData, setFormData] = useState(initialFormData);
  const [showConfirm, setShowConfirm] = useState(false);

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

            {/* Cédula */}
            <div className="col-span-2 sm:col-span-1">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Cédula (opcional)</label>
              <input 
                type="text"
                inputMode="text"
                maxLength={16}
                value={formData.cedula}
                onChange={e => setFormData({...formData, cedula: cedulaLegible(e.target.value)})}
                className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                placeholder="001-010190-0001A"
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
                {opciones('sexos').map(opcion => <option key={opcion.valor} value={opcion.valor}>{opcion.etiqueta}</option>)}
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
                {opciones('gradosAcademicos').map(opcion => <option key={opcion.valor} value={opcion.valor}>{opcion.etiqueta}</option>)}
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
                {opciones('estadosCiviles').map(opcion => <option key={opcion.valor} value={opcion.valor}>{opcion.etiqueta}</option>)}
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

          {isAdmin && periodo && initialData?.id && (
            <DisponibleEnElPeriodo docenteId={initialData.id} periodo={periodo} onChange={onDisponibilidadChange} />
          )}

          {initialData?.id
            ? <Disponibilidad docenteId={initialData.id} />
            : <p className="border-t border-slate-100 pt-5 text-sm text-slate-500">Guarda el docente para registrar su disponibilidad.</p>}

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
