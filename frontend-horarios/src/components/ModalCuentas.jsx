import { useEffect, useState } from 'react';
import { X, Check, Plus } from 'lucide-react';
import { apiRequest } from '../api';
import { useEnums } from '../enums';

const FIELD = 'w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-2.5 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300';
const LABEL = 'block text-sm font-semibold text-slate-700 mb-1.5';

// Los motivos que da el backend: una lista de mensajes (409) o los detalles de un ErrorResponse (400).
async function errorMessages(response) {
  const body = await response.json().catch(() => null);
  const messages = Array.isArray(body) ? body.map(item => item.mensaje) : body?.detalles ?? [];
  return messages.filter(Boolean);
}

function emptyForm() {
  return { nombreCompleto: '', correo: '', password: '', rol: '', facultadId: '', codigoCarrera: '' };
}

export default function ModalCuentas({ onClose }) {
  const { opciones, etiqueta } = useEnums();
  const [cuentas, setCuentas] = useState([]);
  const [facultades, setFacultades] = useState([]);
  const [carreras, setCarreras] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  // null: se ve la tabla. Con {id: null} se crea una cuenta y con {id} se edita esa cuenta.
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(emptyForm);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all(['/api/usuarios', '/api/facultades', '/api/carreras'].map(path =>
      apiRequest(path, { signal: controller.signal }).then(response => {
        if (!response.ok) throw Object.assign(new Error('No se pudo cargar.'), { status: response.status });
        return response.json();
      })))
      .then(([usuarios, listaFacultades, listaCarreras]) => {
        if (controller.signal.aborted) return;
        setCuentas(usuarios);
        setFacultades(listaFacultades);
        setCarreras(listaCarreras);
        setLoading(false);
      })
      .catch(requestError => {
        if (requestError.name === 'AbortError' || requestError.status === 401) return;
        setError('No se pudieron cargar las cuentas.');
        setLoading(false);
      });
    return () => controller.abort();
  }, []);

  // Una carrera tiene un registro por semestre, pero la cuenta se liga a su código.
  const carrerasPorCodigo = [...new Map(carreras.map(carrera => [carrera.codigo, carrera])).values()]
    .sort((a, b) => a.codigo.localeCompare(b.codigo));

  function scopeOf(cuenta) {
    if (cuenta.rol === 'DECANO') return cuenta.facultad?.nombre ?? '—';
    if (cuenta.rol === 'COORDINADOR') return cuenta.codigoCarrera ?? '—';
    return '—';
  }

  function startEditing(cuenta) {
    setError('');
    setEditing({ id: cuenta?.id ?? null });
    setForm(cuenta ? {
      nombreCompleto: cuenta.nombreCompleto,
      correo: cuenta.correo,
      password: '',
      rol: cuenta.rol,
      facultadId: cuenta.facultad?.id ?? '',
      codigoCarrera: cuenta.codigoCarrera ?? '',
    } : { ...emptyForm(), rol: opciones('roles')[0]?.valor ?? '' });
  }

  function cancelEditing() {
    setError('');
    setEditing(null);
  }

  async function save(event) {
    event.preventDefault();
    const body = { nombreCompleto: form.nombreCompleto.trim(), correo: form.correo.trim(), rol: form.rol };
    if (form.password) body.password = form.password;
    if (form.rol === 'DECANO') body.facultadId = form.facultadId;
    if (form.rol === 'COORDINADOR') body.codigoCarrera = form.codigoCarrera;
    setError('');
    setBusy(true);
    try {
      const response = await apiRequest(editing.id ? `/api/usuarios/${editing.id}` : '/api/usuarios', {
        method: editing.id ? 'PUT' : 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      });
      if (response.ok) {
        const guardada = await response.json();
        setCuentas(current => editing.id
          ? current.map(cuenta => cuenta.id === guardada.id ? guardada : cuenta)
          : [...current, guardada]);
        setEditing(null);
      } else if (response.status !== 401) {
        setError((await errorMessages(response)).join(' ') || 'No se pudo guardar la cuenta.');
      }
    } catch (requestError) {
      if (requestError.name !== 'AbortError') setError('Error de red al guardar la cuenta.');
    } finally {
      setBusy(false);
    }
  }

  async function toggle(cuenta) {
    const disabling = cuenta.habilitada;
    if (disabling && !window.confirm(`¿Desactivar la cuenta de ${cuenta.nombreCompleto}? No podrá iniciar sesión hasta que la actives.`)) return;
    setError('');
    setBusy(true);
    try {
      const response = await apiRequest(`/api/usuarios/${cuenta.id}/${disabling ? 'desactivar' : 'activar'}`, { method: 'POST' });
      if (response.ok) {
        const actualizada = await response.json();
        setCuentas(current => current.map(item => item.id === actualizada.id ? actualizada : item));
      } else if (response.status !== 401) {
        setError((await errorMessages(response)).join(' ') || 'No se pudo cambiar el estado de la cuenta.');
      }
    } catch (requestError) {
      if (requestError.name !== 'AbortError') setError('Error de red al cambiar el estado de la cuenta.');
    } finally {
      setBusy(false);
    }
  }

  const errorNote = error && <p role="alert" className="text-sm font-medium text-rose-600">{error}</p>;

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-6">
      <div className="absolute inset-0 bg-slate-900/40 backdrop-blur-sm" onClick={onClose}></div>
      <div className="relative bg-white rounded-2xl shadow-2xl w-full max-w-4xl overflow-hidden flex flex-col max-h-[90vh] animate-in fade-in zoom-in-95 duration-200">
        <div className="px-6 py-4 flex justify-between items-center bg-white border-b border-slate-100">
          <div>
            <h2 className="text-xl font-bold text-slate-800">
              {editing ? (editing.id ? 'Editar cuenta' : 'Nueva cuenta') : 'Cuentas'}
            </h2>
            <p className="text-xs text-slate-500 mt-1">Las cuentas no se borran: se desactivan</p>
          </div>
          <div className="flex items-center gap-3">
            {!editing && !loading && (
              <button type="button" onClick={() => startEditing(null)} className="schedule-action schedule-primary">
                <Plus size={13} /> Nueva cuenta
              </button>
            )}
            <button type="button" onClick={onClose} aria-label="Cerrar cuentas" className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 p-2 rounded-full transition-colors focus:outline-none focus:ring-2 focus:ring-slate-200">
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {editing ? (
          <form onSubmit={save} className="flex min-h-0 flex-1 flex-col">
            <div className="p-6 overflow-y-auto flex-1 space-y-5">
              <div className="grid grid-cols-2 gap-5">
                <div className="col-span-2 sm:col-span-1">
                  <label htmlFor="cuenta-nombre" className={LABEL}>Nombre completo</label>
                  <input id="cuenta-nombre" type="text" required maxLength={100} value={form.nombreCompleto}
                    onChange={e => setForm({ ...form, nombreCompleto: e.target.value })} className={FIELD} />
                </div>
                <div className="col-span-2 sm:col-span-1">
                  <label htmlFor="cuenta-correo" className={LABEL}>Correo</label>
                  <input id="cuenta-correo" type="email" required maxLength={100} value={form.correo}
                    onChange={e => setForm({ ...form, correo: e.target.value })} className={FIELD} />
                </div>
                <div className="col-span-2 sm:col-span-1">
                  <label htmlFor="cuenta-password" className={LABEL}>
                    {editing.id ? 'Nueva contraseña (opcional)' : 'Contraseña inicial'}
                  </label>
                  <input id="cuenta-password" type="password" autoComplete="new-password" minLength={6} maxLength={100}
                    required={!editing.id} value={form.password}
                    onChange={e => setForm({ ...form, password: e.target.value })} className={FIELD} />
                </div>
                <div className="col-span-2 sm:col-span-1">
                  <label htmlFor="cuenta-rol" className={LABEL}>Rol</label>
                  <select id="cuenta-rol" value={form.rol}
                    onChange={e => setForm({ ...form, rol: e.target.value, facultadId: '', codigoCarrera: '' })} className={FIELD}>
                    {opciones('roles').map(opcion => <option key={opcion.valor} value={opcion.valor}>{opcion.etiqueta}</option>)}
                  </select>
                </div>
                {form.rol === 'DECANO' && (
                  <div className="col-span-2">
                    <label htmlFor="cuenta-facultad" className={LABEL}>Facultad</label>
                    <select id="cuenta-facultad" required value={form.facultadId}
                      onChange={e => setForm({ ...form, facultadId: e.target.value })} className={FIELD}>
                      <option value="" disabled>Selecciona una facultad</option>
                      {facultades.map(facultad => <option key={facultad.id} value={facultad.id}>{facultad.nombre}</option>)}
                    </select>
                  </div>
                )}
                {form.rol === 'COORDINADOR' && (
                  <div className="col-span-2">
                    <label htmlFor="cuenta-carrera" className={LABEL}>Carrera</label>
                    <select id="cuenta-carrera" required value={form.codigoCarrera}
                      onChange={e => setForm({ ...form, codigoCarrera: e.target.value })} className={FIELD}>
                      <option value="" disabled>Selecciona una carrera</option>
                      {carrerasPorCodigo.map(carrera => (
                        <option key={carrera.codigo} value={carrera.codigo}>{carrera.codigo} — {carrera.nombre}</option>
                      ))}
                    </select>
                  </div>
                )}
              </div>
              {errorNote}
            </div>
            <div className="px-6 py-4 border-t border-slate-100 bg-slate-50 flex space-x-3">
              <button type="submit" disabled={busy}
                className="px-6 py-2.5 text-sm font-bold text-white bg-teal-600 hover:bg-teal-700 shadow-md hover:shadow-lg rounded-xl transition-all flex items-center disabled:opacity-50">
                <Check className="w-4 h-4 mr-2" />
                Guardar
              </button>
              <button type="button" onClick={cancelEditing}
                className="px-5 py-2.5 text-sm font-bold text-slate-600 hover:text-slate-900 hover:bg-slate-200/50 rounded-xl transition-colors">
                Cancelar
              </button>
            </div>
          </form>
        ) : (
          <div className="p-6 overflow-y-auto flex-1 space-y-4">
            {loading ? (
              <p role="status" className="py-6 text-center text-sm text-slate-500">Cargando cuentas…</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-slate-200 text-xs uppercase tracking-wide text-slate-500">
                      <th className="py-2 pr-3 font-semibold">Nombre</th>
                      <th className="py-2 pr-3 font-semibold">Correo</th>
                      <th className="py-2 pr-3 font-semibold">Rol</th>
                      <th className="py-2 pr-3 font-semibold">Ámbito</th>
                      <th className="py-2 pr-3 font-semibold">Estado</th>
                      <th className="py-2 font-semibold">Acciones</th>
                    </tr>
                  </thead>
                  <tbody>
                    {cuentas.map(cuenta => (
                      <tr key={cuenta.id} className="border-b border-slate-100">
                        <td className="py-2.5 pr-3 font-medium text-slate-800">{cuenta.nombreCompleto}</td>
                        <td className="py-2.5 pr-3 text-slate-600">{cuenta.correo}</td>
                        <td className="py-2.5 pr-3 text-slate-600">{etiqueta('roles', cuenta.rol)}</td>
                        <td className="py-2.5 pr-3 text-slate-600">{scopeOf(cuenta)}</td>
                        <td className="py-2.5 pr-3">
                          <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${cuenta.habilitada ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-600'}`}>
                            {cuenta.habilitada ? 'Activa' : 'Desactivada'}
                          </span>
                        </td>
                        <td className="py-2.5">
                          <div className="flex gap-3">
                            <button type="button" onClick={() => startEditing(cuenta)} className="text-xs font-bold text-teal-600 hover:underline">Editar</button>
                            <button type="button" disabled={busy} onClick={() => toggle(cuenta)}
                              className={`text-xs font-bold hover:underline disabled:opacity-50 ${cuenta.habilitada ? 'text-rose-600' : 'text-teal-600'}`}>
                              {cuenta.habilitada ? 'Desactivar' : 'Activar'}
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                    {cuentas.length === 0 && (
                      <tr><td colSpan={6} className="py-6 text-center text-slate-500">No hay cuentas.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            )}
            {errorNote}
          </div>
        )}
      </div>
    </div>
  );
}
