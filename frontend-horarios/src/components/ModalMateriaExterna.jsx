import { useState } from 'react';
import { X, Check, Trash2, Plus } from 'lucide-react';
import { apiRequest } from '../api';
import { useEnums } from '../enums';

const FIELD = 'w-full bg-slate-50 border border-slate-200 rounded-xl px-3 py-2 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300 disabled:opacity-60 disabled:cursor-not-allowed';

let nextKey = 0;
const newKey = () => `k${nextKey++}`;

// Los motivos que da el backend: una lista de mensajes (409) o los detalles de un ErrorResponse (400).
async function errorMessages(response) {
  const body = await response.json().catch(() => null);
  const messages = Array.isArray(body) ? body.map(item => item.mensaje) : body?.detalles ?? [];
  return messages.filter(Boolean);
}

function emptySession(dia) {
  return { key: newKey(), diaSemana: dia, horaInicio: '08:00', horaFin: '10:00' };
}

export default function ModalMateriaExterna({ isOpen, ...props }) {
  return isOpen ? <FormularioMateriaExterna {...props} /> : null;
}

function FormularioMateriaExterna({ oferta, periodoId, carreraId, canEdit, onClose, onSaved, onDeleted }) {
  const { opciones } = useEnums();
  const primerDia = opciones('diasSemana')[0]?.valor ?? 'LUNES';
  const [materia, setMateria] = useState(oferta?.materia ?? '');
  const [codigo, setCodigo] = useState(oferta?.codigo ?? '');
  const [facultad, setFacultad] = useState(oferta?.facultad ?? '');
  const [grupos, setGrupos] = useState(() => (oferta?.grupos ?? []).map(grupo => ({
    key: newKey(),
    numeroGrupo: grupo.numeroGrupo,
    docente: grupo.docente ?? '',
    sesiones: grupo.sesiones.map(sesion => ({
      key: newKey(),
      diaSemana: sesion.diaSemana,
      horaInicio: sesion.horaInicio.slice(0, 5),
      horaFin: sesion.horaFin.slice(0, 5),
    })),
  })));
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const changeGroup = (key, changes) => setGrupos(current => current.map(grupo => grupo.key === key ? { ...grupo, ...changes } : grupo));
  const changeSession = (groupKey, sessionKey, changes) => setGrupos(current => current.map(grupo => grupo.key !== groupKey ? grupo : {
    ...grupo,
    sesiones: grupo.sesiones.map(sesion => sesion.key === sessionKey ? { ...sesion, ...changes } : sesion),
  }));
  const addGroup = () => setGrupos(current => [...current, {
    key: newKey(),
    numeroGrupo: current.reduce((max, grupo) => Math.max(max, Number(grupo.numeroGrupo) || 0), 0) + 1,
    docente: '',
    sesiones: [emptySession(primerDia)],
  }]);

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
      if (response.status !== 401) setError((await errorMessages(response)).join(' ') || 'No se pudo guardar la materia externa.');
    } catch (requestError) {
      if (requestError.name !== 'AbortError') setError('Error de red al guardar la materia externa.');
    } finally {
      setBusy(false);
    }
    return false;
  }

  // Los campos vacíos se avisan aquí: la validación del backend para ellos responde en inglés.
  function missingField() {
    if (!materia.trim()) return 'Escribe el nombre de la materia.';
    if (!facultad.trim()) return 'Escribe qué facultad la ofrece.';
    if (grupos.some(grupo => !(Number(grupo.numeroGrupo) >= 1))) return 'Cada grupo necesita un número de 1 en adelante.';
    if (grupos.some(grupo => grupo.sesiones.some(sesion => !sesion.horaInicio || !sesion.horaFin))) {
      return 'Completa la hora de inicio y de fin de cada sesión.';
    }
    return '';
  }

  async function save() {
    const missing = missingField();
    if (missing) {
      setError(missing);
      return;
    }
    const ok = await send(oferta ? `/api/ofertas-externas/${oferta.id}` : '/api/ofertas-externas', oferta ? 'PUT' : 'POST', {
      periodoAcademicoId: periodoId,
      carreraId,
      materia,
      codigo: codigo || null,
      facultad,
      grupos: grupos.map(grupo => ({
        numeroGrupo: Number(grupo.numeroGrupo),
        docente: grupo.docente || null,
        sesiones: grupo.sesiones.map(({ diaSemana, horaInicio, horaFin }) => ({ diaSemana, horaInicio, horaFin })),
      })),
    });
    if (ok) onSaved();
  }

  async function remove() {
    if (!window.confirm(`¿Borrar ${materia}? Sus grupos dejarán de verse en el horario.`)) return;
    if (await send(`/api/ofertas-externas/${oferta.id}`, 'DELETE')) onDeleted();
  }

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-6">
      <div className="absolute inset-0 bg-slate-900/40 backdrop-blur-sm" onClick={onClose}></div>
      <div role="dialog" aria-label={oferta ? 'Materia externa' : 'Nueva materia externa'}
        className="relative bg-white rounded-2xl shadow-2xl w-full max-w-2xl overflow-hidden flex flex-col max-h-[90vh]">
        <div className="px-6 py-4 flex justify-between items-center bg-white border-b border-slate-100">
          <div>
            <h2 className="text-xl font-bold text-slate-800">{oferta ? 'Materia externa' : 'Nueva materia externa'}</h2>
            <p className="text-xs text-slate-500 mt-1">No va en el Excel de Sala Docente: la reporta la facultad que la ofrece.</p>
          </div>
          <button type="button" aria-label="Cerrar" onClick={onClose} className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 p-2 rounded-full transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-6 overflow-y-auto flex-1 space-y-6">
          <div className="grid grid-cols-2 gap-5">
            <label className="col-span-2 sm:col-span-1 text-sm font-semibold text-slate-700">
              Materia
              <input type="text" maxLength={150} value={materia} disabled={!canEdit} onChange={e => setMateria(e.target.value)} className={`${FIELD} mt-1.5`} />
            </label>
            <label className="col-span-2 sm:col-span-1 text-sm font-semibold text-slate-700">
              Código (opcional)
              <input type="text" maxLength={20} value={codigo} disabled={!canEdit} onChange={e => setCodigo(e.target.value)} className={`${FIELD} mt-1.5`} />
            </label>
            <label className="col-span-2 text-sm font-semibold text-slate-700">
              Ofrecida por
              <input type="text" maxLength={150} value={facultad} disabled={!canEdit} placeholder="Facultad de Humanidades"
                onChange={e => setFacultad(e.target.value)} className={`${FIELD} mt-1.5`} />
            </label>
          </div>

          <section className="space-y-3">
            <div>
              <h3 className="text-sm font-bold text-slate-800">Grupos</h3>
              <p className="text-xs text-slate-500">Registra solo los grupos que le encajan a esta carrera, con el número que les dio la otra facultad.</p>
            </div>
            {grupos.map(grupo => (
              <div key={grupo.key} className="space-y-3 rounded-xl border border-slate-200 p-4">
                <div className="grid grid-cols-2 gap-3">
                  <label className="text-xs font-semibold text-slate-700">
                    Número de grupo
                    <input type="number" min="1" value={grupo.numeroGrupo} disabled={!canEdit}
                      onChange={e => changeGroup(grupo.key, { numeroGrupo: e.target.value })} className={`${FIELD} mt-1`} />
                  </label>
                  <label className="text-xs font-semibold text-slate-700">
                    Docente (opcional)
                    <input type="text" maxLength={150} value={grupo.docente} disabled={!canEdit}
                      onChange={e => changeGroup(grupo.key, { docente: e.target.value })} className={`${FIELD} mt-1`} />
                  </label>
                </div>
                {grupo.sesiones.map((sesion, index) => (
                  <div key={sesion.key} className="grid grid-cols-[1fr_1fr_1fr_auto] items-end gap-2">
                    <label className="text-xs font-semibold text-slate-700">
                      Día
                      <select value={sesion.diaSemana} disabled={!canEdit} aria-label={`Día de la sesión ${index + 1}`}
                        onChange={e => changeSession(grupo.key, sesion.key, { diaSemana: e.target.value })} className={`${FIELD} mt-1`}>
                        {opciones('diasSemana').map(dia => <option key={dia.valor} value={dia.valor}>{dia.etiqueta}</option>)}
                      </select>
                    </label>
                    <label className="text-xs font-semibold text-slate-700">
                      Hora de inicio
                      <input type="time" value={sesion.horaInicio} disabled={!canEdit}
                        onChange={e => changeSession(grupo.key, sesion.key, { horaInicio: e.target.value })} className={`${FIELD} mt-1`} />
                    </label>
                    <label className="text-xs font-semibold text-slate-700">
                      Hora de fin
                      <input type="time" value={sesion.horaFin} disabled={!canEdit}
                        onChange={e => changeSession(grupo.key, sesion.key, { horaFin: e.target.value })} className={`${FIELD} mt-1`} />
                    </label>
                    {canEdit && (
                      <button type="button" aria-label={`Quitar la sesión ${index + 1}`} className="mb-1 rounded-lg p-2 text-slate-400 hover:bg-rose-50 hover:text-rose-500"
                        onClick={() => changeGroup(grupo.key, { sesiones: grupo.sesiones.filter(item => item.key !== sesion.key) })}>
                        <X className="w-4 h-4" />
                      </button>
                    )}
                  </div>
                ))}
                {canEdit && (
                  <div className="flex gap-4">
                    <button type="button" className="flex items-center gap-1 text-xs font-bold text-teal-600 hover:underline"
                      onClick={() => changeGroup(grupo.key, { sesiones: [...grupo.sesiones, emptySession(primerDia)] })}>
                      <Plus className="w-3.5 h-3.5" /> Añadir sesión
                    </button>
                    <button type="button" className="text-xs font-bold text-rose-600 hover:underline"
                      onClick={() => setGrupos(current => current.filter(item => item.key !== grupo.key))}>
                      Quitar grupo
                    </button>
                  </div>
                )}
              </div>
            ))}
            {canEdit && (
              <button type="button" onClick={addGroup} className="flex items-center gap-1 text-sm font-bold text-teal-600 hover:underline">
                <Plus className="w-4 h-4" /> Añadir grupo
              </button>
            )}
          </section>

          {error && <p role="alert" className="text-sm font-medium text-rose-600">{error}</p>}
        </div>

        <div className="px-6 py-4 border-t border-slate-100 bg-slate-50 flex justify-between items-center">
          <div className="flex space-x-3">
            {canEdit && (
              <button type="button" onClick={save} disabled={busy}
                className="px-6 py-2.5 text-sm font-bold text-white bg-teal-600 hover:bg-teal-700 shadow-md rounded-xl transition-all flex items-center disabled:opacity-50">
                <Check className="w-4 h-4 mr-2" />
                Guardar
              </button>
            )}
            <button type="button" onClick={onClose}
              className="px-5 py-2.5 text-sm font-bold text-slate-600 hover:text-slate-900 hover:bg-slate-200/50 rounded-xl transition-colors">
              {canEdit ? 'Cancelar' : 'Cerrar'}
            </button>
          </div>
          {canEdit && oferta && (
            <button type="button" onClick={remove} disabled={busy} title="Borrar materia externa"
              className="p-2.5 rounded-xl border-2 border-rose-200 text-rose-400 hover:bg-rose-50 hover:border-rose-300 hover:text-rose-500 transition-colors disabled:opacity-50">
              <Trash2 className="w-5 h-5" />
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
