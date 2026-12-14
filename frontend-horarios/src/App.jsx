import { apiRequest, endSession, savedToken, startSession } from './api';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import TopBar from './components/TopBar';
import Sidebar from './components/Sidebar';
import MainGrid from './components/MainGrid';
import LoginScreen from './components/LoginScreen';
import ScheduleFilters from './components/ScheduleFilters';
import { academicTerm } from './schedule';
import { useEnums } from './enums';
import EnumsProvider from './components/EnumsProvider';
import ModalNuevaClase from './components/ModalNuevaClase';
import ModalDocente from './components/ModalDocente';
import ModalMateria from './components/ModalMateria';
import ModalMateriaExterna from './components/ModalMateriaExterna';
import ModalCarrera from './components/ModalCarrera';
import ModalExportacion from './components/ModalExportacion';
import PanelVersiones from './components/PanelVersiones';
import { DndContext, DragOverlay } from '@dnd-kit/core';
import { Calendar, X } from 'lucide-react';

// Borra y falla si el backend no lo hizo (un 404 cuenta como ya borrado).
// Si falla, el error lleva el motivo que dio el backend: una lista de mensajes (409, por
// ejemplo "La materia tiene 2 clases programadas") o los detalles de un ErrorResponse.
async function deleteOrThrow(path) {
  const response = await apiRequest(path, { method: 'DELETE' });
  if (!response.ok && response.status !== 404) {
    throw Object.assign(new Error('No se pudo eliminar.'), { status: response.status, reasons: await reasonsFrom(response) });
  }
}

// Qué borraría una materia o una carrera (GET .../borrado) y qué lo impide. Si no responde bien,
// lanza el mismo error que un borrado fallido.
async function fetchPlanDeBorrado(path) {
  const response = await apiRequest(path);
  if (!response.ok) {
    throw Object.assign(new Error('No se pudo consultar el borrado.'), { status: response.status, reasons: await reasonsFrom(response) });
  }
  return response.json();
}

const lineas = items => items.map(item => `- ${item}`).join('\n');

// Los motivos que da el backend al rechazar algo: una lista de mensajes (409) o los
// detalles de un ErrorResponse.
async function reasonsFrom(response) {
  const body = await response.json().catch(() => null);
  const reasons = Array.isArray(body) ? body.map(item => item.mensaje) : body?.detalles ?? [];
  return reasons.filter(Boolean);
}

// El backend lista las clases de una versión. Para buscar en todos los horarios se piden
// versión por versión y se juntan: una clase compartida sale en varias y se cuenta una vez.
async function fetchTodasLasClases() {
  const response = await apiRequest('/api/horario-versiones');
  if (!response.ok) return [];
  const listas = await Promise.all((await response.json()).map(async version => {
    const clases = await apiRequest(`/api/clases-programadas?horarioVersionId=${version.id}`);
    return clases.ok ? clases.json() : [];
  }));
  return [...new Map(listas.flat().map(clase => [clase.id, clase])).values()];
}

// Devuelve false si no hay que hacer nada más: la petición se canceló o la sesión venció.
function reportDeleteFailure(error, what) {
  if (error.name === 'AbortError' || error.status === 401) return false;
  if (error.status === 409 && error.reasons?.length) alert(`No se pudo eliminar ${what}:\n${error.reasons.join('\n')}`);
  else alert(error.status === 403 ? `No tienes permiso para eliminar ${what}.`
    : error.status ? `No se pudo eliminar ${what}.` : `Error de red al eliminar ${what}.`);
  return true;
}

function identityFrom(usuario) {
  return { rol: usuario.rol, facultadId: usuario.facultad?.id ?? null, codigoCarrera: usuario.codigoCarrera ?? null };
}

function App() {
  const [identity, setIdentity] = useState(null);
  const [expired, setExpired] = useState(false);
  const [restoring, setRestoring] = useState(() => Boolean(savedToken()));

  const signOut = useCallback((sessionExpired = false) => {
    endSession();
    setIdentity(null);
    setExpired(sessionExpired);
  }, []);

  // Al recargar, retoma la sesión guardada. El rol y el ámbito se piden al backend
  // en lugar de guardarlos, y un token vencido termina en el login.
  useEffect(() => {
    if (!restoring) return;
    const controller = new AbortController();
    startSession(savedToken(), () => signOut(true));
    apiRequest('/api/auth/me', { signal: controller.signal })
      .then(async response => {
        if (response.ok) {
          const usuario = await response.json();
          if (!controller.signal.aborted) setIdentity(identityFrom(usuario));
        } else if (response.status !== 401) {
          signOut();
        }
      })
      .catch(error => { if (error.name !== 'AbortError') signOut(); })
      .finally(() => { if (!controller.signal.aborted) setRestoring(false); });
    return () => controller.abort();
  }, [restoring, signOut]);

  if (restoring) {
    return (
      <main className="jaguar-login flex min-h-[100dvh] items-center justify-center bg-white">
        <p role="status" className="text-sm text-gray-500">Cargando…</p>
      </main>
    );
  }

  if (!identity) {
    return <LoginScreen expired={expired} onLogin={(token, userIdentity) => {
      startSession(token, () => signOut(true));
      setExpired(false);
      setIdentity(userIdentity);
    }} />;
  }

  return (
    <EnumsProvider>
      <ScheduleWorkspace identity={identity} onLogout={() => signOut()} />
    </EnumsProvider>
  );
}

function ScheduleWorkspace({ identity, onLogout }) {
  const { rol: role, facultadId, codigoCarrera } = identity;
  const { etiqueta } = useEnums();
  const hasScheduleAccess = useCallback(carrera => {
    if (role === 'COORDINADOR') return Boolean(codigoCarrera && carrera.codigo?.toUpperCase() === codigoCarrera.toUpperCase());
    if (role === 'DECANO') return Boolean(facultadId && carrera.facultad?.id === facultadId);
    return role === 'ADMINISTRADOR';
  }, [role, codigoCarrera, facultadId]);
  const canSchedule = role === 'COORDINADOR';
  const canEdit = role === 'COORDINADOR' || role === 'ADMINISTRADOR';
  const [materias, setMaterias] = useState([]);
  const [clasesProgramadas, setClasesProgramadas] = useState([]);
  const [docentes, setDocentes] = useState([]);
  const [carreras, setCarreras] = useState([]);
  const [selectedCarreraId, setSelectedCarreraId] = useState(null);
  const [versiones, setVersiones] = useState([]);
  const [periodoActivoId, setPeriodoActivoId] = useState(null);
  const [periodoActivo, setPeriodoActivo] = useState(null);
  // Los ids de los docentes disponibles en el período del horario que se ve. null mientras no carga.
  const [docentesDelPeriodo, setDocentesDelPeriodo] = useState(null);
  const periodoVistoRef = useRef(null);
  const [ofertasCargadas, setOfertasCargadas] = useState({ clave: '', lista: [] });
  const [modalOferta, setModalOferta] = useState({ open: false, oferta: null });
  const periodoActivoRef = useRef(null);
  const [periodoActivoCargado, setPeriodoActivoCargado] = useState(false);
  const carreraRef = useRef(null);
  const [filterDocente, setFilterDocente] = useState('');
  const activeRequest = useRef(null);
  const undoTimer = useRef(null);
  
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [modalData, setModalData] = useState(null); 
  const [claseSeleccionada, setClaseSeleccionada] = useState(null);
  
  const [isModalDocenteOpen, setIsModalDocenteOpen] = useState(false);
  const [docenteSeleccionado, setDocenteSeleccionado] = useState(null);

  const [isModalMateriaOpen, setIsModalMateriaOpen] = useState(false);
  const [materiaSeleccionada, setMateriaSeleccionada] = useState(null);

  const [isModalCarreraOpen, setIsModalCarreraOpen] = useState(false);
  const [carreraSeleccionada, setCarreraSeleccionada] = useState(null);

  const [isPanelVersionesOpen, setIsPanelVersionesOpen] = useState(false);
  const [isModalExportacionOpen, setIsModalExportacionOpen] = useState(false);
  
  const [activeToast, setActiveToast] = useState(null);

  const showUndoToast = (message, onUndo, onCommit) => {
    if (activeToast) {
      activeToast.onCommit();
      clearTimeout(activeToast.timerId);
    }
    const id = Date.now();
    const timerId = setTimeout(() => {
      onCommit();
      setActiveToast(current => current?.id === id ? null : current);
    }, 5000);
    undoTimer.current = timerId;
    setActiveToast({ id, message, onUndo, onCommit, timerId });
  };

  const handleUndoToast = () => {
    if (activeToast) {
      clearTimeout(activeToast.timerId);
      activeToast.onUndo();
      setActiveToast(null);
    }
  };
  
  useEffect(() => () => clearTimeout(undoTimer.current), []);

  const [activeDragId, setActiveDragId] = useState(null);
  const [selectedVersionId, setSelectedVersionId] = useState(null);

  const fetchMaterias = useCallback(async signal => {
    try {
      const response = await apiRequest('/api/materias', { signal });
      if (response.ok) {
        const data = await response.json();
        if (signal?.aborted) return;
        setMaterias(data);
      } else {
        console.error("Error al obtener materias", response.status);
      }
    } catch (error) {
      if (error.name !== 'AbortError') console.error("Error de red al obtener materias.");
    }
  }, []);

  const fetchDocentesDelPeriodo = useCallback((periodoId, signal) => {
    if (!periodoId) return Promise.resolve();
    return apiRequest(`/api/docentes/activos?periodoId=${periodoId}`, { signal })
      .then(response => response.ok ? response.json() : null)
      .then(data => { if (data && !signal?.aborted) setDocentesDelPeriodo(new Set(data.map(docente => docente.id))); })
      .catch(error => { if (error.name !== 'AbortError') console.error('Error de red al obtener los docentes del período.'); });
  }, []);

  const fetchDocentes = useCallback(async signal => {
    try {
      const response = await apiRequest('/api/docentes', { signal });
      if (response.ok) {
        const data = await response.json();
        if (signal?.aborted) return;
        setDocentes(data);
        fetchDocentesDelPeriodo(periodoVistoRef.current, signal);
      } else {
        console.error("Error al obtener docentes", response.status);
      }
    } catch (error) {
      if (error.name !== 'AbortError') console.error("Error de red al obtener docentes.");
    }
  }, [fetchDocentesDelPeriodo]);

  const fetchCarreras = useCallback(async signal => {
    try {
      const response = await apiRequest('/api/carreras', { signal });
      if (response.ok) {
        const data = await response.json();
        if (signal?.aborted) return;
        setCarreras(data);
        const permitted = data.filter(hasScheduleAccess);
        setSelectedCarreraId(previous => permitted.some(carrera => carrera.id === previous)
          ? previous
          : permitted[0]?.id ?? null);
      } else {
        console.error("Error al obtener carreras", response.status);
      }
    } catch (error) {
      if (error.name !== 'AbortError') console.error("Error de red al obtener carreras.");
    }
  }, [hasScheduleAccess]);

  const fetchPeriodoActivo = useCallback(async signal => {
    try {
      const response = await apiRequest('/api/periodos-academicos/activo', { signal });
      if (signal?.aborted) return null;
      const periodo = response.ok ? await response.json() : null;
      const activo = periodo?.id ?? null;
      periodoActivoRef.current = activo;
      setPeriodoActivoId(activo);
      setPeriodoActivo(periodo);
      return activo;
    } catch (error) {
      if (error.name !== 'AbortError') console.error('Error al obtener el período activo.');
      return null;
    } finally {
      if (!signal?.aborted) setPeriodoActivoCargado(true);
    }
  }, []);

  // Las versiones de la carrera-semestre elegida, las más recientes primero: por año y semestre
  // del período y luego por número.
  // irAlActivo: mostrar la versión más reciente del período activo aunque la elegida siga existiendo.
  const fetchVersiones = useCallback(async (signal, { irAlActivo = false } = {}) => {
    if (!selectedCarreraId) {
      setVersiones([]);
      return;
    }
    try {
      const response = await apiRequest(`/api/horario-versiones?carreraId=${selectedCarreraId}`, { signal });
      if (response.ok) {
        const data = await response.json();
        const sorted = data.map(version => ({ ...version, term: academicTerm(version.periodoAcademico) }))
          .sort((a, b) => b.periodoAcademico.anio - a.periodoAcademico.anio
            || b.periodoAcademico.semestre - a.periodoAcademico.semestre
            || b.numeroVersion - a.numeroVersion);
        // Si mientras tanto se eligió otra carrera, estas versiones ya no sirven.
        if (signal?.aborted || carreraRef.current !== selectedCarreraId) return;
        setVersiones(sorted);
        setSelectedVersionId(previous => !irAlActivo && sorted.some(version => version.id === previous)
          ? previous
          : (sorted.find(version => version.periodoAcademico.id === periodoActivoRef.current) ?? sorted[0])?.id ?? null);
      }
    } catch (error) {
      if (error.name !== 'AbortError') console.error('Error al obtener versiones.');
    }
  }, [selectedCarreraId]);

  const fetchClases = useCallback(async versionId => {
    if (!versionId) return;
    activeRequest.current?.abort();
    const controller = new AbortController();
    activeRequest.current = controller;
    try {
      const response = await apiRequest(`/api/clases-programadas?horarioVersionId=${versionId}`, { signal: controller.signal });
      if (response.ok) {
        const data = await response.json();
        const mappedData = data.map(c => ({
          id: c.id,
          materia: c.materia,
          docente: c.docente ? `${c.docente.nombres} ${c.docente.apellidos}` : 'Por asignar',
          grupo: c.numeroGrupo,
          estudiantes: c.grupo?.cantidadEstudiantes ?? '',
          modalidad: c.modalidadAsignada,
          estado: c.estado,
          observaciones: c.observaciones,
          justificacionBloqueo: c.justificacionBloqueo ?? '',
          aula: c.ambiente,
          sesiones: (c.sesiones || []).map(s => ({
            id: s.id,
            dia: s.diaSemana,
            horaInicio: s.horaInicio.substring(0, 5),
            horaFin: s.horaFin.substring(0, 5)
          })),
          docenteObj: c.docente,
          carrerasIds: c.carreras ? c.carreras.map(cr => cr.id) : [],
          // Una clase compartida vive en la versión de su carrera dueña: en las demás es de solo lectura.
          propia: c.horarioVersion.id === versionId,
          carreraDuena: c.horarioVersion.carrera,
          compartidaCon: (c.carreras || []).filter(k => k.id !== c.horarioVersion.carrera.id),
          creadoPorNombre: c.creadoPor?.nombreCompleto ?? null,
          ultimaEdicion: c.modificadoPor ? { nombre: c.modificadoPor.nombreCompleto, fecha: c.fechaModificacion } : null
        }));
        if (!controller.signal.aborted) setClasesProgramadas(mappedData);
      }
    } catch (error) {
      if (error.name !== 'AbortError') console.error("Error al obtener clases programadas.");
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    // The catalog callbacks update state after their HTTP responses.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    fetchPeriodoActivo(controller.signal);
    fetchMaterias(controller.signal);
    fetchDocentes(controller.signal);
    fetchCarreras(controller.signal);
    return () => controller.abort();
  }, [fetchPeriodoActivo, fetchMaterias, fetchDocentes, fetchCarreras]);

  // Al elegir otra carrera-semestre se muestra su versión más reciente del período activo.
  useEffect(() => {
    carreraRef.current = selectedCarreraId;
    if (!selectedCarreraId || !periodoActivoCargado) return;
    const controller = new AbortController();
    // The version loader updates state after the HTTP response.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    fetchVersiones(controller.signal, { irAlActivo: true });
    return () => controller.abort();
  }, [selectedCarreraId, periodoActivoCargado, fetchVersiones]);

  const currentVersion = versiones.find(version => version.id === selectedVersionId) ?? versiones[0];
  const currentVersionId = currentVersion?.id;

  // El catálogo de la barra lateral es el del período del horario que se ve.
  const periodoVistoId = currentVersion?.periodoAcademico?.id;
  useEffect(() => {
    periodoVistoRef.current = periodoVistoId ?? null;
    const controller = new AbortController();
    fetchDocentesDelPeriodo(periodoVistoId, controller.signal);
    return () => controller.abort();
  }, [periodoVistoId, fetchDocentesDelPeriodo]);

  // Las materias externas del semestre que se ve: son de la carrera-semestre y el período, no de una versión.
  const carreraVistaId = currentVersion?.carrera?.id;
  const claveOfertas = `${periodoVistoId}|${carreraVistaId}`;
  const ofertasExternas = useMemo(
    () => periodoVistoId && carreraVistaId && ofertasCargadas.clave === claveOfertas ? ofertasCargadas.lista : [],
    [periodoVistoId, carreraVistaId, claveOfertas, ofertasCargadas]);
  const fetchOfertasExternas = useCallback(signal => {
    if (!periodoVistoId || !carreraVistaId) return Promise.resolve();
    return apiRequest(`/api/ofertas-externas?periodoId=${periodoVistoId}&carreraId=${carreraVistaId}`, { signal })
      .then(response => response.ok ? response.json() : [])
      .then(lista => { if (!signal?.aborted) setOfertasCargadas({ clave: `${periodoVistoId}|${carreraVistaId}`, lista }); })
      .catch(error => { if (error.name !== 'AbortError') console.error('Error de red al obtener las materias externas.'); });
  }, [periodoVistoId, carreraVistaId]);
  useEffect(() => {
    const controller = new AbortController();
    fetchOfertasExternas(controller.signal);
    return () => controller.abort();
  }, [fetchOfertasExternas]);
  const canEditOfertas = role === 'COORDINADOR' && Boolean(currentVersion);
  // Un bloque por grupo externo, solo para dibujarlos en la cuadrícula: el resto de la app usa solo las clases.
  const bloquesExternos = useMemo(() => ofertasExternas.flatMap(oferta => oferta.grupos.map(grupo => ({
    id: `externa-${grupo.id}`,
    externa: true,
    oferta,
    materia: { nombre: oferta.materia, codigo: oferta.codigo },
    grupo: grupo.numeroGrupo,
    docente: grupo.docente ?? '',
    docenteObj: null,
    facultad: oferta.facultad,
    sesiones: grupo.sesiones.map(sesion => ({
      dia: sesion.diaSemana,
      horaInicio: sesion.horaInicio.slice(0, 5),
      horaFin: sesion.horaFin.slice(0, 5),
    })),
    compartidaCon: [],
    propia: false,
  }))), [ofertasExternas]);
  const visibleCareers = carreras.filter(hasScheduleAccess);
  // Solo un borrador se edita: las demás versiones quedan intactas y se cambian creando una nueva.
  const canEditSchedule = canSchedule && Boolean(currentVersion?.editable);

  useEffect(() => {
    // The class loader updates state after the HTTP response.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    fetchClases(currentVersionId);
    return () => activeRequest.current?.abort();
  }, [currentVersionId, fetchClases]);

  function selectVersion(id) {
    if (id === currentVersionId) return;
    setClasesProgramadas([]);
    setSelectedVersionId(id);
  }

  function selectCarrera(id) {
    if (id === selectedCarreraId) return;
    setClasesProgramadas([]);
    setVersiones([]);
    setSelectedVersionId(null);
    setSelectedCarreraId(id);
  }

  const handleClonarVersion = async () => {
    if (!currentVersion) return;
    try {
      const res = await apiRequest(`/api/horario-versiones/${currentVersion.id}/duplicar`, {
        method: 'POST'
      });
      if (res.ok) {
        const nuevaVersion = await res.json();
        await fetchVersiones();
        setSelectedVersionId(nuevaVersion.id);
      } else if (res.status !== 401) {
        const reasons = await reasonsFrom(res);
        alert(reasons.length ? `No se pudo crear la versión:\n${reasons.join('\n')}` : 'Error al duplicar versión');
      }
    } catch (error) {
      if (error.name !== 'AbortError') alert('Error de red al duplicar la versión.');
    }
  };

  // Solo cambia las observaciones: el estado avanza con handleChangeVersionState.
  const handleUpdateVersion = async (versionId, field, value) => {
    const v = versiones.find(v => v.id === versionId);
    if (!v || field !== 'observaciones') return;

    const requestBody = {
      periodoAcademicoId: v.periodoAcademico.id,
      numeroVersion: v.numeroVersion,
      observaciones: value
    };

    try {
      const res = await apiRequest(`/api/horario-versiones/${versionId}`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json'
        },
        body: JSON.stringify(requestBody)
      });
      if (res.ok) {
        fetchVersiones();
      } else if (res.status !== 401) {
        alert("Error al actualizar la versión");
      }
    } catch (e) {
      console.error(e);
    }
  };

  const handleChangeVersionState = async (version, estado) => {
    const nombre = `la versión ${version.numeroVersion}`;
    const confirmations = {
      EN_REVISION: `¿Cerrar ${nombre}? Ya no se podrá editar hasta reabrirla.`,
      APROBADA: `¿Marcar ${nombre} como aprobada? Es definitivo: para cambiarla después habrá que crear una versión nueva.`,
      RECHAZADA: `¿Marcar ${nombre} como rechazada? Es definitivo: para corregirla habrá que crear una versión nueva.`,
    };
    if (confirmations[estado] && !window.confirm(confirmations[estado])) return false;
    try {
      const res = await apiRequest(`/api/horario-versiones/${version.id}/estado`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ estado })
      });
      if (res.ok) {
        await fetchVersiones();
        return true;
      }
      if (res.status !== 401) {
        const reasons = await reasonsFrom(res);
        alert(reasons.length ? reasons.join('\n') : `No se pudo cambiar el estado de ${nombre}.`);
      }
    } catch (error) {
      if (error.name !== 'AbortError') alert('Error de red al cambiar el estado de la versión.');
    }
    return false;
  };

  const handleDeleteVersion = async version => {
    if (!window.confirm(`¿Eliminar la versión ${version.numeroVersion}? También se borrarán sus clases. No se puede deshacer.`)) return;
    try {
      await deleteOrThrow(`/api/horario-versiones/${version.id}`);
    } catch (error) {
      reportDeleteFailure(error, `la versión ${version.numeroVersion}`);
    }
    fetchVersiones();
  };

  const handleDeleteClase = id => {
    const clase = clasesProgramadas.find(current => current.id === id);
    // Una clase compartida solo la borra su carrera dueña.
    if (!clase?.propia) return;
    if (!window.confirm('¿Está seguro de eliminar esta clase?')) return;

    const request = activeRequest.current;
    const restore = () => {
      if (request !== activeRequest.current || request?.signal.aborted) return;
      setClasesProgramadas(current => current.some(item => item.id === id) ? current : [...current, clase]);
    };

    setClasesProgramadas(current => current.filter(item => item.id !== id));
    setIsModalOpen(false);
    setModalData(null);
    setClaseSeleccionada(null);

    showUndoToast('Clase eliminada.', restore, async () => {
      try {
        const response = await apiRequest(`/api/clases-programadas/${id}`, { method: 'DELETE' });
        if (response.ok || response.status === 404 || response.status === 401) return;

        restore();
        if (response.status === 409) {
          // Por ejemplo, la versión ya no está en borrador: mostrar el motivo y bloquear la cuadrícula.
          const reasons = await reasonsFrom(response);
          alert(reasons.length ? `No se pudo eliminar la clase:\n${reasons.join('\n')}` : 'No se pudo eliminar la clase.');
          fetchVersiones();
          return;
        }
        alert(response.status === 403 ? 'No tienes permiso para eliminar esta clase.' : 'No se pudo eliminar la clase.');
      } catch (error) {
        if (error.name === 'AbortError') return;
        restore();
        alert('Error de red al eliminar la clase.');
      }
    });
  };

  // Tras un borrado a medias, volver a lo que de verdad quedó en el backend.
  function reloadAfterFailedDelete() {
    fetchMaterias();
    fetchCarreras();
    fetchClases(currentVersionId);
  }

  const handleDeleteDocente = async (id) => {
    try {
      const docenteClases = (await fetchTodasLasClases()).filter(c => c.docente && c.docente.id === id);
      if (docenteClases.length > 0) {
        alert(`No se puede borrar el docente porque tiene ${docenteClases.length} clase(s) asignada(s).`);
        return;
      }
    } catch (e) { console.error(e); }

    if (!window.confirm("¿Está seguro de eliminar este docente?")) return;

    const docente = docentes.find(d => d.id === id);
    if (!docente) return;
    
    setDocentes(prev => prev.filter(d => d.id !== id));
    setIsModalDocenteOpen(false);

    showUndoToast(
      `Docente ${docente.nombres} eliminado.`,
      () => {
        setDocentes(prev => [...prev, docente]);
      },
      async () => {
        try {
          await deleteOrThrow(`/api/docentes/${id}`);
        } catch (error) {
          if (reportDeleteFailure(error, 'el docente')) fetchDocentes();
        }
      }
    );
  };

  const handleDeleteMateria = async (id) => {
    const materia = materias.find(m => m.id === id);
    if (!materia) return;
    try {
      const plan = await fetchPlanDeBorrado(`/api/materias/${id}/borrado`);
      if (plan.impedimentos.length > 0) {
        window.alert(`No se puede borrar ${materia.nombre}:\n${lineas(plan.impedimentos.map(i => i.mensaje))}`);
        return;
      }
      const mensaje = plan.seBorran.length === 0
        ? `¿Borrar la materia ${materia.nombre}?`
        : `Al borrar ${materia.nombre} también se borran estas clases:\n${lineas(plan.seBorran)}\n\n¿Continuar?`;
      if (!window.confirm(mensaje)) return;

      const quitadas = clasesProgramadas.filter(c => c.materia && c.materia.id === id);
      setMaterias(prev => prev.filter(m => m.id !== id));
      setClasesProgramadas(prev => prev.filter(c => !(c.materia && c.materia.id === id)));
      setIsModalMateriaOpen(false);

      showUndoToast(
        `Materia ${materia.nombre} eliminada.`,
        () => {
          setMaterias(prev => [...prev, materia]);
          setClasesProgramadas(prev => [...prev, ...quitadas]);
        },
        async () => {
          try {
            await deleteOrThrow(`/api/materias/${id}`);
          } catch (error) {
            if (reportDeleteFailure(error, 'la materia y sus clases')) reloadAfterFailedDelete();
          }
        }
      );
    } catch (error) {
      reportDeleteFailure(error, 'la materia');
    }
  };

  const handleDeleteCarrera = async (id) => {
    const carrera = carreras.find(c => c.id === id);
    if (!carrera) return;
    const descripcion = `${carrera.nombre} (semestre ${carrera.semestre})`;
    try {
      const plan = await fetchPlanDeBorrado(`/api/carreras/${id}/borrado`);
      if (plan.impedimentos.length > 0) {
        window.alert(`No se puede borrar ${descripcion}:\n${lineas(plan.impedimentos.map(i => i.mensaje))}`);
        return;
      }
      const bloques = [
        plan.seBorran.length > 0 && `Se borran estas clases:\n${lineas(plan.seBorran)}`,
        plan.seQuitan.length > 0 && `Dejan de verse en ${descripcion}, pero siguen en su carrera:\n${lineas(plan.seQuitan)}`,
        plan.materiasExternas.length > 0 && `Se borran estas materias externas:\n${lineas(plan.materiasExternas)}`,
      ].filter(Boolean);
      if (!window.confirm([...bloques, `¿Borrar ${descripcion}?`].join('\n\n'))) return;

      const quitadas = clasesProgramadas.filter(c => c.carreras && c.carreras.some(car => car.id === id));
      setCarreras(prev => prev.filter(c => c.id !== id));
      if (selectedCarreraId === id) setSelectedCarreraId('');
      setClasesProgramadas(prev => prev.filter(c => !(c.carreras && c.carreras.some(car => car.id === id))));
      setIsModalCarreraOpen(false);

      showUndoToast(
        `Carrera ${carrera.nombre} eliminada.`,
        () => {
          setCarreras(prev => [...prev, carrera]);
          setClasesProgramadas(prev => [...prev, ...quitadas]);
        },
        async () => {
          try {
            await deleteOrThrow(`/api/carreras/${id}`);
          } catch (error) {
            if (reportDeleteFailure(error, 'la carrera y sus clases')) reloadAfterFailedDelete();
          }
        }
      );
    } catch (error) {
      reportDeleteFailure(error, 'la carrera');
    }
  };

  // El color vive en el backend: todos los usuarios ven el mismo.
  const handleTeacherColor = async (docente, color) => {
    try {
      const response = await apiRequest(`/api/docentes/${docente.id}/color`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ color }),
      });
      if (response.ok) {
        const actualizado = await response.json();
        setDocentes(current => current.map(item => item.id === actualizado.id ? actualizado : item));
        fetchClases(currentVersion?.id);
      } else if (response.status !== 401) {
        const reasons = await reasonsFrom(response);
        alert(reasons.length ? reasons.join('\n') : 'No se pudo guardar el color.');
      }
    } catch (error) {
      if (error.name !== 'AbortError') alert('No se pudo guardar el color.');
    }
  };

  const handleDragStart = (event) => {
    setActiveDragId(event.active.id);
  };

  const handleDragEnd = (event) => {
    setActiveDragId(null);
    const { active, over } = event;

    if (over && canEditSchedule) {
      // Opened modal with dropped subject and target cell info
      const materiaId = active.id;
      const targetCellId = over.id; // e.g. "Lunes-08:00"
      
      const materia = (materias || []).find(m => m.id === materiaId);
      
      setModalData({
        materia,
        initialCell: targetCellId,
      });
      setIsModalOpen(true);
    }
  };

  const handleCellClick = (day, time) => {
    setModalData({
      materia: null,
      initialCell: `${day}-${time}`
    });
    setClaseSeleccionada(null);
    setIsModalOpen(true);
  };

  const handleClassClick = (clase) => {
    if (!clase.propia) return;
    setClaseSeleccionada(clase);
    setIsModalOpen(true);
  };

  return (
    <DndContext onDragStart={handleDragStart} onDragEnd={handleDragEnd} onDragCancel={() => setActiveDragId(null)}>
      <div className="jaguar-workspace selection:bg-teal-200">
        <TopBar 
          currentVersion={currentVersion}
          canSchedule={canSchedule}
          canEdit={canEdit}
          isAdmin={role === 'ADMINISTRADOR'}
          onPeriodsChanged={async ({ irAlActivo = false } = {}) => {
            await fetchPeriodoActivo();
            await fetchVersiones(undefined, { irAlActivo });
          }}
          onDocentesChanged={() => fetchDocentes()}
          onLogout={onLogout}
          onOpenVersiones={() => setIsPanelVersionesOpen(true)}
          onExportar={() => setIsModalExportacionOpen(true)}
          carreras={visibleCareers}
          selectedCarreraId={selectedCarreraId}
          onCarreraChange={selectCarrera}
          onImportSuccess={() => fetchClases(currentVersionId)}
        />
        <div className="flex min-h-0 flex-1 flex-col overflow-hidden md:flex-row">
          <Sidebar 
            materias={materias} 
            docentes={docentes}
            docentesDelPeriodo={docentesDelPeriodo}
            ofertasExternas={ofertasExternas}
            canEditOfertas={canEditOfertas}
            onAddOfertaExterna={() => setModalOferta({ open: true, oferta: null })}
            onOpenOfertaExterna={oferta => setModalOferta({ open: true, oferta })}
            isAdmin={role === 'ADMINISTRADOR'}
            carreras={carreras}
            canEdit={canEdit}
            canSchedule={canEditSchedule}
            onTeacherColor={handleTeacherColor}
            onAddDocente={() => {
              setDocenteSeleccionado(null);
              setIsModalDocenteOpen(true);
            }}
            onEditDocente={(docente) => {
              setDocenteSeleccionado(docente);
              setIsModalDocenteOpen(true);
            }}
            onAddMateria={() => {
              setMateriaSeleccionada(null);
              setIsModalMateriaOpen(true);
            }}
            onEditMateria={(materia) => {
              setMateriaSeleccionada(materia);
              setIsModalMateriaOpen(true);
            }}
            onAddCarrera={() => {
              setCarreraSeleccionada(null);
              setIsModalCarreraOpen(true);
            }}
            onEditCarrera={(carrera) => {
              setCarreraSeleccionada(carrera);
              setIsModalCarreraOpen(true);
            }}
          />
          <section className="flex min-h-0 min-w-0 flex-1 flex-col" aria-label="Horario">
            <ScheduleFilters versions={versiones} version={currentVersion} onVersionChange={selectVersion}
              docentes={docentes} docenteId={filterDocente} onDocenteChange={setFilterDocente}
              onClear={() => {
                setFilterDocente('');
                selectVersion((versiones.find(version => version.periodoAcademico.id === periodoActivoId) ?? versiones[0])?.id);
              }} />
          {!canSchedule && <p className="bg-[#fdf0ef] px-4 py-2 text-xs font-semibold text-[#a23331]">Horario en modo solo lectura</p>}
          {canSchedule && currentVersion && !currentVersion.editable && (
            <div role="status" className="flex flex-wrap items-center gap-x-3 gap-y-1.5 bg-[#fdf0ef] px-4 py-2 text-xs font-semibold text-[#a23331]">
              <span className="mr-auto">
                La versión {currentVersion.numeroVersion} está {etiqueta('estadosVersion', currentVersion.estado).toLowerCase()}: no se puede editar.
              </span>
              {currentVersion.estadosSiguientes?.includes('BORRADOR') && (
                <button type="button" className="underline hover:no-underline" onClick={() => handleChangeVersionState(currentVersion, 'BORRADOR')}>
                  Reabrir
                </button>
              )}
              <button type="button" className="underline hover:no-underline" onClick={handleClonarVersion}>
                Crear versión nueva para editar
              </button>
            </div>
          )}
          {!selectedCarreraId || !currentVersionId ? (
            <div className="flex-1 flex flex-col items-center justify-center bg-slate-50 dark:bg-slate-900 transition-colors">
              <div className="w-16 h-16 mb-4 rounded-full bg-slate-100 dark:bg-slate-800 flex items-center justify-center shadow-inner">
                <Calendar className="w-8 h-8 text-slate-400 dark:text-slate-500" />
              </div>
              <h2 className="text-xl font-bold text-slate-700 dark:text-slate-200 mb-2">Selecciona una Carrera</h2>
              <p className="text-slate-500 dark:text-slate-400 text-center max-w-md">
                Elige una carrera en el menú desplegable superior para ver y gestionar su horario correspondiente.
              </p>
            </div>
          ) : (
            <MainGrid 
              clases={[...clasesProgramadas, ...bloquesExternos]}
              onExternalClick={oferta => setModalOferta({ open: true, oferta })}
              version={currentVersion}
              canSchedule={canEditSchedule}
              docenteId={filterDocente}
              onCellClick={handleCellClick} 
              onClassClick={handleClassClick}
              onDeleteClass={handleDeleteClase}
            />
          )}
          </section>
        </div>
        
        <ModalNuevaClase 
          isOpen={isModalOpen} 
          onClose={() => {
            setIsModalOpen(false);
            setModalData(null);
            setClaseSeleccionada(null);
          }} 
          initialData={modalData}
          claseSeleccionada={claseSeleccionada}
          materias={materias}
          versionId={currentVersion?.id}
          periodoId={currentVersion?.periodoAcademico?.id}
          carreraId={selectedCarreraId}
          carreras={carreras}
          onVersionLocked={() => fetchVersiones()}
          onSave={async () => {
            await fetchClases(currentVersion?.id);
            setIsModalOpen(false);
            setModalData(null);
            setClaseSeleccionada(null);
          }}
          onDelete={() => claseSeleccionada && handleDeleteClase(claseSeleccionada.id)}
        />

        <ModalDocente 
          isOpen={isModalDocenteOpen}
          onClose={() => setIsModalDocenteOpen(false)}
          initialData={docenteSeleccionado}
          // El mismo período que el catálogo de la barra lateral: el del horario que se ve.
          periodo={currentVersion?.periodoAcademico ?? periodoActivo}
          isAdmin={role === 'ADMINISTRADOR'}
          onDisponibilidadChange={() => fetchDocentes()}
          onSave={async (docenteData) => {
            try {
              const periodoId = currentVersion?.periodoAcademico?.id;
              const url = docenteSeleccionado 
                ? `/api/docentes/${docenteSeleccionado.id}`
                : `/api/docentes${periodoId ? `?periodoId=${periodoId}` : ''}`;
              const method = docenteSeleccionado ? 'PUT' : 'POST';

              const response = await apiRequest(url, {
                method,
                headers: {
                  'Content-Type': 'application/json'
                },
                body: JSON.stringify(docenteData)
              });

              if (response.ok) {
                await fetchDocentes();
                setIsModalDocenteOpen(false);
              } else if (response.status !== 401) {
                // Un correo que ya existe no se duplica: si falta en el semestre, se ofrece agregarlo.
                const body = await response.clone().json().catch(() => null);
                const existente = response.status === 409 && Array.isArray(body)
                  ? body.find(mensaje => mensaje.codigo === 'DOCENTE_EXISTENTE')
                  : null;
                if (existente && !existente.disponible) {
                  if (window.confirm(`${existente.mensaje} ¿Agregarlo a este semestre?`)) {
                    const agregado = await apiRequest(`/api/docentes/${existente.docenteId}/periodos/${periodoId}`, { method: 'POST' });
                    if (agregado.ok) {
                      await fetchDocentes();
                      setIsModalDocenteOpen(false);
                    } else if (agregado.status !== 401) {
                      alert((await reasonsFrom(agregado)).join('\n') || 'No se pudo agregar el docente al semestre.');
                    }
                  }
                } else if (existente) {
                  alert(existente.mensaje);
                } else {
                  const reasons = await reasonsFrom(response);
                  alert(reasons.length ? reasons.join('\n') : 'No se pudo guardar el docente.');
                }
              }
            } catch (error) {
              console.error("Error de red al guardar docente:", error);
            }
          }}
          onDelete={() => docenteSeleccionado && handleDeleteDocente(docenteSeleccionado.id)}
        />

        <ModalMateriaExterna
          isOpen={modalOferta.open}
          oferta={modalOferta.oferta}
          periodoId={periodoVistoId}
          carreraId={carreraVistaId}
          canEdit={canEditOfertas}
          onClose={() => setModalOferta({ open: false, oferta: null })}
          onSaved={() => { setModalOferta({ open: false, oferta: null }); fetchOfertasExternas(); }}
          onDeleted={() => { setModalOferta({ open: false, oferta: null }); fetchOfertasExternas(); }}
        />

        <ModalMateria 
          isOpen={isModalMateriaOpen}
          onClose={() => setIsModalMateriaOpen(false)}
          initialData={materiaSeleccionada}
          onSave={async (materiaData) => {
            try {
              const url = materiaSeleccionada 
                ? `/api/materias/${materiaSeleccionada.id}`
                : '/api/materias';
              const method = materiaSeleccionada ? 'PUT' : 'POST';

              const response = await apiRequest(url, {
                method,
                headers: {
                  'Content-Type': 'application/json'
                },
                body: JSON.stringify(materiaData)
              });

              if (response.ok) {
                await fetchMaterias();
                setIsModalMateriaOpen(false);
              } else if (response.status !== 401) {
                const reasons = await reasonsFrom(response);
                alert(reasons.length ? reasons.join('\n') : 'No se pudo guardar la materia.');
              }
            } catch (error) {
              console.error("Error de red al guardar materia:", error);
            }
          }}
          onDelete={() => materiaSeleccionada && handleDeleteMateria(materiaSeleccionada.id)}
        />

        <ModalCarrera 
          isOpen={isModalCarreraOpen}
          onClose={() => setIsModalCarreraOpen(false)}
          initialData={carreraSeleccionada}
          onSave={async (carreraData) => {
            try {
              const url = carreraSeleccionada 
                ? `/api/carreras/${carreraSeleccionada.id}`
                : '/api/carreras';
              const method = carreraSeleccionada ? 'PUT' : 'POST';

              const response = await apiRequest(url, {
                method,
                headers: {
                  'Content-Type': 'application/json'
                },
                body: JSON.stringify(carreraData)
              });

              if (response.ok) {
                await fetchCarreras();
                setIsModalCarreraOpen(false);
              } else if (response.status !== 401) {
                const reasons = await reasonsFrom(response);
                alert(reasons.length ? reasons.join('\n') : 'No se pudo guardar la carrera.');
              }
            } catch (error) {
              console.error("Error de red al guardar carrera:", error);
            }
          }}
          onDelete={() => carreraSeleccionada && handleDeleteCarrera(carreraSeleccionada.id)}
        />

        <PanelVersiones 
          isOpen={isPanelVersionesOpen}
          onClose={() => setIsPanelVersionesOpen(false)}
          versiones={versiones.filter(version => version.periodoAcademico.id === currentVersion?.periodoAcademico.id)}
          selectedVersionId={selectedVersionId}
          onSelectVersion={selectVersion}
          canEdit={canSchedule}
          onClonarVersion={handleClonarVersion}
          onUpdateVersion={handleUpdateVersion}
          onChangeState={handleChangeVersionState}
          onDeleteVersion={handleDeleteVersion}
        />

        {isModalExportacionOpen && <ModalExportacion
          isOpen={isModalExportacionOpen}
          onClose={() => setIsModalExportacionOpen(false)}
          version={currentVersion}
          onCloseVersion={() => handleChangeVersionState(currentVersion, 'EN_REVISION')}
          onExportSuccess={() => {
            fetchVersiones();
            fetchClases(currentVersion?.id);
          }}
        />}

        {activeToast && (
          <div className="fixed bottom-6 right-6 w-96 max-w-[calc(100%-3rem)] bg-[#1a2b33] text-white px-5 py-4 rounded-2xl shadow-2xl flex items-center gap-4 z-[300] animate-in slide-in-from-bottom-5 fade-in duration-300 pointer-events-auto">
            <span className="text-sm font-medium">{activeToast.message}</span>
            <div className="w-px h-4 bg-slate-700"></div>
            <button onClick={handleUndoToast} className="text-teal-400 hover:text-teal-300 text-sm font-bold transition-colors">
              Deshacer
            </button>
            <button onClick={() => { activeToast.onCommit(); clearTimeout(activeToast.timerId); setActiveToast(null); }} className="text-slate-400 hover:text-slate-200 ml-1">
              <X className="w-4 h-4" />
            </button>
          </div>
        )}
        
        <DragOverlay dropAnimation={null}>
          {activeDragId ? (
            <div 
              style={{ transformOrigin: '0 0' }}
              className="m-0 p-3.5 bg-white dark:bg-slate-800 border border-teal-500 rounded-xl shadow-2xl opacity-90 rotate-2 flex items-center w-[288px]"
            >
               <div className="w-1.5 h-10 bg-teal-600 rounded-full mr-3"></div>
               <div>
                  <p className="font-bold text-xs text-slate-400 uppercase tracking-wider mb-0.5">
                    {(materias || []).find(m => m.id === activeDragId)?.codigo}
                  </p>
                  <p className="font-bold text-sm text-slate-800 dark:text-slate-100 leading-tight">
                    {(materias || []).find(m => m.id === activeDragId)?.nombre}
                  </p>
               </div>
            </div>
          ) : null}
        </DragOverlay>
      </div>
    </DndContext>
  );
}

export default App;
