// Backend simulado para la demo publicada (se compila solo con VITE_DEMO=true).
// Responde las mismas rutas que SistemaHorarios, con sus permisos por rol y sus reglas de
// horario, sobre datos de ejemplo que viven en el navegador: cada pestaña empieza con los
// mismos datos y los cambios duran hasta cerrarla.
import seed from './seed.json';

export const DEMO_PASSWORD = 'demo1234';

const DB_KEY = 'jaguarbox.demo.db';
const XLSX = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';
const plantillaUrl = new URL('./plantilla-docentes.xlsx', import.meta.url).href;
const horarioUrl = new URL('./horario-ejemplo.xlsx', import.meta.url).href;

let db = load();

function load() {
  try {
    const saved = sessionStorage.getItem(DB_KEY);
    if (saved) return JSON.parse(saved);
  } catch {
    // Sin almacenamiento: se empieza de cero.
  }
  return structuredClone(seed);
}

function save() {
  try {
    sessionStorage.setItem(DB_KEY, JSON.stringify(db));
  } catch {
    // Sin almacenamiento, los cambios duran hasta recargar.
  }
}

// ---------- Utilidades ----------

const pad = (n, size = 2) => String(n).padStart(size, '0');
function now() {
  const d = new Date();
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}.${pad(d.getMilliseconds(), 3)}`;
}
const newId = () => crypto.randomUUID();
const hora = t => (t == null ? null : t.length === 5 ? `${t}:00` : t);
const hhmm = t => t.slice(0, 5);
const minutos = t => {
  const [h, m] = t.split(':').map(Number);
  return h * 60 + m;
};
const blank = value => value == null || String(value).trim() === '';
const dia = valor => (db.enums.diasSemana.find(d => d.valor === valor)?.etiqueta ?? valor).toLowerCase();
// Como String.compareTo de Java: por código de carácter, sin reglas de idioma.
const porTexto = (a, b) => (a < b ? -1 : a > b ? 1 : 0);
const enumerar = nombres => nombres.length <= 1 ? (nombres[0] ?? '')
  : `${nombres.slice(0, -1).join(', ')} y ${nombres[nombres.length - 1]}`;

class HttpError {
  constructor(response) {
    this.response = response;
  }
}
const json = (status, body) => new Response(JSON.stringify(body), {
  status,
  headers: { 'Content-Type': 'application/json' },
});
const ok = body => json(200, body);
const noContent = () => new Response(null, { status: 204 });
const fail = (status, error, detalles) => {
  throw new HttpError(json(status, { timestamp: now(), status, error, detalles }));
};
const notFound = mensaje => fail(404, 'Recurso no encontrado', [mensaje]);
const badRequest = mensaje => fail(400, 'Solicitud inválida', [mensaje]);
const invalid = detalles => fail(400, 'Datos inválidos', detalles);
const denied = mensaje => fail(403, 'Acceso denegado', [mensaje]);
const conflict = mensajes => {
  throw new HttpError(json(409, mensajes));
};
const integrity = () => fail(409, 'Conflicto de integridad',
  ['Ya existe un registro con esos datos, o los datos apuntan a algo que no existe.']);
const error = (codigo, mensaje) => ({ codigo, severidad: 'ERROR', mensaje });
const advertencia = (codigo, mensaje) => ({ codigo, severidad: 'ADVERTENCIA', mensaje });
const regla = (codigo, mensaje) => conflict([error(codigo, mensaje)]);
const isoUtc = () => new Date().toISOString();
const forbidden = path => {
  throw new HttpError(json(403, { timestamp: isoUtc(), status: 403, error: 'Forbidden', message: 'Forbidden', path }));
};

// Validación de campos al estilo de MensajesDeValidacion: "Falta el código.", etc.
function requeridos(body, campos) {
  const faltan = campos.filter(([campo]) => blank(body?.[campo])).map(([, frase]) => frase);
  if (faltan.length) invalid(faltan);
}

// ---------- Búsquedas ----------

const buscar = (lista, id, que) => lista.find(item => item.id === id) ?? notFound(`${que}: ${id}`);
const carrera = id => db.carreras.find(item => item.id === id) ?? null;
const usuario = id => db.usuarios.find(item => item.id === id) ?? null;
const periodo = id => db.periodos.find(item => item.id === id) ?? null;
const version = id => db.versiones.find(item => item.id === id) ?? null;
const materia = id => db.materias.find(item => item.id === id) ?? null;
const docente = id => db.docentes.find(item => item.id === id) ?? null;
const duenaDe = clase => carrera(version(clase.versionId).carreraId);
const corta = c => `${c.nombre} (semestre ${c.semestre})`;
const periodoActivo = () => periodo(db.configuracion.periodoActivoId);

// ---------- Serialización (las mismas formas que el backend) ----------

const fechas = item => ({ fechaCreacion: item.fechaCreacion ?? null, fechaActualizacion: item.fechaActualizacion ?? null });
const facultadDto = id => {
  const facultad = db.facultades.find(item => item.id === id);
  return facultad ? { ...facultad } : null;
};
const carreraDto = c => ({
  codigo: c.codigo, descripcion: c.descripcion ?? null, facultad: facultadDto(c.facultadId), ...fechas(c),
  id: c.id, nombre: c.nombre, semestre: c.semestre,
});
const usuarioDto = u => u ? {
  codigoCarrera: u.codigoCarrera ?? null, correo: u.correo, facultad: facultadDto(u.facultadId), ...fechas(u),
  habilitada: u.habilitada, id: u.id, nombreCompleto: u.nombreCompleto, rol: u.rol,
} : null;
const periodoDto = p => p ? { ...p, rangoFechasValido: p.fechaInicio <= p.fechaFin } : null;
const SIGUIENTES = {
  BORRADOR: ['EN_REVISION'], EN_REVISION: ['BORRADOR'], EXPORTADA: ['APROBADA', 'RECHAZADA'], APROBADA: [], RECHAZADA: [],
};
const FRASE = {
  BORRADOR: 'en borrador', EN_REVISION: 'en revisión', EXPORTADA: 'exportada', APROBADA: 'aprobada', RECHAZADA: 'rechazada',
};
const versionDto = v => ({
  carrera: carreraDto(carrera(v.carreraId)), editable: v.estado === 'BORRADOR', estado: v.estado,
  estadosSiguientes: SIGUIENTES[v.estado], ...fechas(v), id: v.id, modificadoPor: usuarioDto(usuario(v.modificadoPorId)),
  numeroVersion: v.numeroVersion, observaciones: v.observaciones ?? null, periodoAcademico: periodoDto(periodo(v.periodoId)),
  usuario: usuarioDto(usuario(v.usuarioId)),
});
const materiaDto = m => {
  const resto = { ...m };
  delete resto.carreraIds;
  return resto;
};

// Un coordinador o un decano ve los datos personales de los docentes de sus carreras y de los
// que no tienen clases; de los demás, solo el nombre, el grado y el color.
function conAccesoCompleto(me) {
  const conClases = new Set(db.clases.map(clase => clase.docenteId).filter(Boolean));
  const ids = new Set(db.docentes.filter(d => !conClases.has(d.id)).map(d => d.id));
  for (const clase of db.clases) {
    if (!clase.docenteId) continue;
    const carreras = clase.carreraIds.map(carrera).filter(Boolean);
    if (me.rol === 'COORDINADOR' && carreras.some(c => mismaCarrera(me, c))) ids.add(clase.docenteId);
    if (me.rol === 'DECANO' && carreras.some(c => c.facultadId === me.facultadId)) ids.add(clase.docenteId);
  }
  return ids;
}
function docenteDto(d, ctx) {
  if (ctx.me.rol === 'ADMINISTRADOR') return { ...d };
  ctx.acceso ??= conAccesoCompleto(ctx.me);
  if (ctx.acceso.has(d.id)) return { ...d };
  return {
    apellidos: d.apellidos, cedula: null, color: d.color, correoInstitucional: null, domicilio: null, estadoCivil: null,
    estadoCivilParaExcel: '', expDocente: null, expLaboral: null, fechaActualizacion: null, fechaCreacion: null,
    id: d.id, nombres: d.nombres, sexo: null, telefono: null, ultimoGradoAcad: d.ultimoGradoAcad,
  };
}
const claseDto = (c, ctx) => ({
  ambiente: c.ambiente ?? '', carreras: c.carreraIds.map(carrera).filter(Boolean).map(carreraDto),
  creadoPor: usuarioDto(usuario(c.creadoPorId)), docente: c.docenteId ? docenteDto(docente(c.docenteId), ctx) : null,
  estado: c.estado, ...fechas(c), fechaModificacion: c.fechaModificacion ?? null, grupo: { ...c.grupo },
  horarioVersion: versionDto(version(c.versionId)), id: c.id, justificacionBloqueo: c.justificacionBloqueo ?? null,
  materia: materiaDto(materia(c.materiaId)), modalidadAsignada: c.modalidadAsignada,
  modificadoPor: usuarioDto(usuario(c.modificadoPorId)), numeroGrupo: c.grupo.numero, observaciones: c.observaciones ?? null,
  sesiones: c.sesiones.map(s => ({ ...s, rangoHorasValido: true, salon: null })),
});
const ofertaDto = o => ({
  carrera: carreraDto(carrera(o.carreraId)), codigo: o.codigo ?? null, facultad: o.facultad, ...fechas(o),
  grupos: o.grupos, id: o.id, materia: o.materia, periodoAcademico: periodoDto(periodo(o.periodoId)),
});
const bloqueoDto = b => ({
  carreraOrigen: b.carreraOrigen ?? null, diaSemana: b.diaSemana, docente: { ...docente(b.docenteId) },
  ...fechas(b), horaFin: b.horaFin, horaInicio: b.horaInicio, id: b.id, observacion: b.observacion ?? null,
  rangoHorasValido: true,
});
const configuracionDto = () => ({
  diasAlertaEnviado: db.configuracion.diasAlertaEnviado, id: db.configuracion.id, periodoActivo: periodoDto(periodoActivo()),
});

// ---------- Acceso (AccesoService) ----------

const mismaCarrera = (me, c) => Boolean(me.codigoCarrera && c?.codigo
  && me.codigoCarrera.toUpperCase() === c.codigo.toUpperCase());
function puedeVer(me, c) {
  if (me.rol === 'ADMINISTRADOR') return true;
  if (me.rol === 'DECANO') return Boolean(me.facultadId && c.facultadId === me.facultadId);
  return mismaCarrera(me, c);
}
const exigirVer = (me, c) => puedeVer(me, c) || denied(`No tienes acceso a la carrera ${c.nombre}.`);
const exigirEditar = (me, c) => mismaCarrera(me, c) || denied(`Solo el coordinador de ${c.nombre} puede modificar su horario.`);
function exigirEditarClase(me, clase) {
  const duena = duenaDe(clase);
  if (!mismaCarrera(me, duena)) denied(`Esta clase es del horario de ${corta(duena)}: solo su coordinador puede modificarla.`);
}
function exigirEditarSemestresDe(me, codigo) {
  if (me.rol === 'COORDINADOR' && (!codigo || codigo.toUpperCase() !== me.codigoCarrera?.toUpperCase())) {
    denied(`Solo puedes modificar los semestres de tu carrera (${me.codigoCarrera}).`);
  }
}
function exigirEditarMateria(me, m) {
  if (me.rol === 'COORDINADOR' && m.carreraIds.length > 0
    && !m.carreraIds.map(carrera).some(c => mismaCarrera(me, c))) {
    denied(`La materia ${m.nombre} no está en el plan de tu carrera.`);
  }
}
function exigirEditarDocente(ctx, d) {
  if (ctx.me.rol !== 'COORDINADOR') return;
  ctx.acceso ??= conAccesoCompleto(ctx.me);
  if (!ctx.acceso.has(d.id)) denied(`${d.nombres} ${d.apellidos} da clases en otras carreras y no en la tuya.`);
}

// Los permisos por ruta de SecurityConfig: quién puede llamar a cada ruta.
function guard(method, path, me) {
  const es = (...roles) => roles.includes(me.rol) || forbidden(path);
  if (path.startsWith('/api/usuarios')) return es('ADMINISTRADOR');
  if (path.startsWith('/api/facultades')) return method === 'GET' || es('ADMINISTRADOR');
  if (path.startsWith('/api/periodos-academicos')) return method === 'GET' || es('ADMINISTRADOR');
  if (method === 'PUT' && path === '/api/configuracion/periodo-activo') return es('ADMINISTRADOR');
  if (path.startsWith('/api/salones') && method !== 'GET') return es('ADMINISTRADOR');
  if (method === 'GET' && /^\/api\/exportaciones\/[^/]+\/archivo$/.test(path)) return es('COORDINADOR');
  if (method === 'PUT' && /^\/api\/notificaciones\/[^/]+\/leer$/.test(path)) return true;
  if (method === 'GET' && /^\/api\/(materias|carreras)\/[^/]+\/borrado$/.test(path)) return es('ADMINISTRADOR', 'COORDINADOR');
  if (method === 'GET') return true;
  if (/^\/api\/(clases-programadas|horario-versiones|exportaciones|ofertas-externas)(\/|$)/.test(path)) return es('COORDINADOR');
  return es('ADMINISTRADOR', 'COORDINADOR');
}

// ---------- Versiones vigentes ----------

function vigente(periodoId, carreraId) {
  return db.versiones
    .filter(v => v.periodoId === periodoId && v.carreraId === carreraId)
    .sort((a, b) => b.numeroVersion - a.numeroVersion)[0] ?? null;
}
function soloVigentes(clases) {
  return clases.filter(clase => {
    const v = version(clase.versionId);
    return vigente(v.periodoId, v.carreraId)?.id === v.id;
  });
}
function compartidasQueVe(periodoId, carreraId) {
  return soloVigentes(db.clases.filter(clase => {
    const v = version(clase.versionId);
    return v.periodoId === periodoId && v.carreraId !== carreraId && clase.carreraIds.includes(carreraId);
  }));
}
function clasesQueVe(periodoId, carreraId, propia) {
  const v = propia ?? vigente(periodoId, carreraId);
  return [...(v ? db.clases.filter(clase => clase.versionId === v.id) : []), ...compartidasQueVe(periodoId, carreraId)];
}
function clasesVigentesDeOtrasCarreras(periodoId, carreraExcluida, docenteId) {
  return soloVigentes(db.clases.filter(clase => {
    const v = version(clase.versionId);
    return clase.docenteId === docenteId && v.periodoId === periodoId && v.carreraId !== carreraExcluida;
  }));
}

// ---------- Docentes del período ----------

const listaDelPeriodo = p => db.docentesPeriodo[p.id] ?? [];
const disponible = (d, p) => !p.listaDocentesImportada || listaDelPeriodo(p).includes(d.id);
const porApellidos = (a, b) => porTexto(a.apellidos, b.apellidos) || porTexto(a.nombres, b.nombres);
function agregarAlPeriodo(d, p) {
  if (p.listaDocentesImportada && !listaDelPeriodo(p).includes(d.id)) db.docentesPeriodo[p.id] = [...listaDelPeriodo(p), d.id];
}

// ---------- Reglas del horario (ValidadorHorarioService) ----------

const seCruzan = (a, b) => a.diaSemana === b.diaSemana
  && minutos(a.horaInicio) < minutos(b.horaFin) && minutos(b.horaInicio) < minutos(a.horaFin);
const duracion = s => minutos(s.horaFin) - minutos(s.horaInicio);
const nombreDocente = d => `${d.nombres} ${d.apellidos}`;

function bloqueoQueChoca(clase) {
  if (!clase.docenteId) return null;
  const bloqueos = db.bloqueos.filter(b => b.docenteId === clase.docenteId);
  for (const sesion of clase.sesiones) {
    const choque = bloqueos.find(b => seCruzan(sesion, b));
    if (choque) return choque;
  }
  return null;
}
function mensajeDeBloqueo(d, b) {
  const origen = blank(b.carreraOrigen) ? '' : ` (da clases en ${b.carreraOrigen})`;
  return `${nombreDocente(d)} no está disponible el ${dia(b.diaSemana)} de ${hhmm(b.horaInicio)} a ${hhmm(b.horaFin)}${origen}.`;
}

function validarAsignacion(cand, existenteId) {
  const mensajes = [];
  const v = version(cand.versionId);
  const p = periodo(v.periodoId);

  // Bloques continuos de 30 minutos.
  for (const s of cand.sesiones) {
    if (!(minutos(s.horaInicio) < minutos(s.horaFin))) {
      mensajes.push(error('BLOQUE_INVALIDO', 'Cada sesion debe iniciar antes de finalizar.'));
      break;
    }
    if (duracion(s) % 30 !== 0) {
      mensajes.push(error('BLOQUE_NO_CONTINUO', 'Las sesiones deben usar bloques continuos de 30 minutos.'));
      break;
    }
  }

  // Las sesiones de la misma clase no se cruzan entre sí.
  cruce: for (let i = 0; i < cand.sesiones.length; i++) {
    for (let j = i + 1; j < cand.sesiones.length; j++) {
      const [una, otra] = [cand.sesiones[i], cand.sesiones[j]];
      if (seCruzan(una, otra)) {
        mensajes.push(error('SESIONES_SE_CRUZAN', `Las sesiones de la clase se cruzan entre sí: ${dia(una.diaSemana)} de `
          + `${hhmm(una.horaInicio)} a ${hhmm(una.horaFin)} y de ${hhmm(otra.horaInicio)} a ${hhmm(otra.horaFin)}.`));
        break cruce;
      }
    }
  }

  // Una materia y un número de grupo son una sola clase en lo que ve cada carrera.
  const m = materia(cand.materiaId);
  for (const c of cand.carreraIds.map(carrera)) {
    const repetida = clasesQueVe(p.id, c.id, c.id === v.carreraId ? v : null)
      .filter(clase => clase.versionId === v.id || duenaDe(clase).id !== v.carreraId)
      .some(clase => clase.id !== existenteId && clase.materiaId === cand.materiaId && clase.grupo.numero === cand.grupo.numero);
    if (repetida) {
      mensajes.push(error('MATERIA_GRUPO_DUPLICADO', `Ya existe ${m.nombre} grupo ${cand.grupo.numero} en el horario de `
        + `${corta(c)}. Agrega las sesiones a esa clase en lugar de crear otra.`));
      break;
    }
  }

  const d = cand.docenteId ? docente(cand.docenteId) : null;
  if (d && !disponible(d, p)) {
    mensajes.push(error('DOCENTE_NO_DISPONIBLE', `${nombreDocente(d)} no está disponible en ${p.nombre}. Elige otro docente `
      + 'o agrégalo al semestre con «Añadir profesor» y su correo.'));
  }

  if (d) {
    const suyas = [
      ...db.clases.filter(clase => clase.versionId === v.id && clase.docenteId === d.id),
      ...clasesVigentesDeOtrasCarreras(p.id, v.carreraId, d.id),
    ];
    const choque = suyas.find(clase => clase.id !== existenteId
      && cand.sesiones.some(s => clase.sesiones.some(otra => seCruzan(s, otra))));
    if (choque) {
      mensajes.push(error('CONFLICTO_DOCENTE', `El docente ya tiene clase en ese horario: ${materia(choque.materiaId).nombre} `
        + `grupo ${choque.grupo.numero} de ${corta(duenaDe(choque))}.`));
    }
    const bloqueo = bloqueoQueChoca(cand);
    if (bloqueo) {
      const texto = mensajeDeBloqueo(d, bloqueo);
      mensajes.push(cand.justificacionBloqueo == null
        ? error('BLOQUEO_DOCENTE_EXTERNO', `${texto} Si el docente aceptó dar clase en ese horario, escribe la justificación de la excepción.`)
        : advertencia('BLOQUEO_DOCENTE_EXTERNO', `${texto} Excepción justificada: ${cand.justificacionBloqueo}`));
    }
  }

  if (cand.modalidadAsignada === 'VIRTUAL' && cand.sesiones.some(s => minutos(s.horaInicio) < 17 * 60)) {
    mensajes.push(advertencia('VIRTUALIDAD', 'Las clases virtuales no pueden iniciar antes de las 5:00 p.m.'));
  }

  const asignados = db.clases
    .filter(clase => clase.versionId === v.id && clase.id !== existenteId
      && clase.materiaId === cand.materiaId && clase.grupo.numero === cand.grupo.numero)
    .flatMap(clase => clase.sesiones)
    .reduce((total, s) => total + duracion(s), 0)
    + cand.sesiones.reduce((total, s) => total + duracion(s), 0);
  if (Math.floor(asignados / 60) > m.horasSemanales) {
    mensajes.push(error('CARGA_MATERIA', 'La materia supera las horas requeridas para este grupo.'));
  }

  return { valido: !mensajes.some(item => item.severidad === 'ERROR'), mensajes };
}

function bloqueoDeVersion(v) {
  if (v.estado === 'BORRADOR') return null;
  const salida = SIGUIENTES[v.estado].includes('BORRADOR')
    ? ' Reábrela o crea una versión nueva para hacer cambios.'
    : ' Crea una versión nueva para hacer cambios.';
  return error('VERSION_NO_EDITABLE', `La versión ${v.numeroVersion} está ${FRASE[v.estado]} y sus clases ya no se cambian.${salida}`);
}
function exigirEditable(v) {
  const bloqueo = bloqueoDeVersion(v);
  if (bloqueo) conflict([bloqueo]);
}

// Arma la clase candidata con lo que manda el formulario, como ClaseProgramadaService.construir.
function construirClase(body) {
  const faltan = [];
  if (blank(body?.horarioVersionId)) faltan.push('Falta la versión del horario.');
  if (blank(body?.materiaId)) faltan.push('Falta la materia.');
  if (!Array.isArray(body?.carreraIds) || body.carreraIds.length === 0) faltan.push('Faltan las carreras.');
  if (body?.numeroGrupo == null) faltan.push('Falta el grupo.');
  if (body?.cantidadEstudiantes != null && body.cantidadEstudiantes < 0) faltan.push('La cantidad de estudiantes debe ser 0 o más.');
  if (blank(body?.modalidadAsignada)) faltan.push('Falta la modalidad.');
  if (!Array.isArray(body?.sesiones) || body.sesiones.length === 0) faltan.push('Faltan las sesiones.');
  else if (body.sesiones.some(s => blank(s.diaSemana) || blank(s.horaInicio) || blank(s.horaFin))) {
    faltan.push('Falta el día o la hora de alguna sesión.');
  }
  if (faltan.length) invalid(faltan);
  buscar(db.versiones, body.horarioVersionId, 'HorarioVersion no encontrada');
  if (!blank(body.docenteId)) buscar(db.docentes, body.docenteId, 'Docente no encontrado');
  buscar(db.materias, body.materiaId, 'Materia no encontrada');
  const carreraIds = [...new Set(body.carreraIds)].filter(id => carrera(id));
  if (carreraIds.length === 0) badRequest('Debe seleccionar al menos una carrera válida.');
  return {
    versionId: body.horarioVersionId,
    materiaId: body.materiaId,
    docenteId: blank(body.docenteId) ? null : body.docenteId,
    carreraIds,
    grupo: { numero: Number(body.numeroGrupo), cantidadEstudiantes: body.cantidadEstudiantes ?? null },
    modalidadAsignada: body.modalidadAsignada,
    observaciones: body.observaciones ?? null,
    justificacionBloqueo: blank(body.justificacionBloqueo) ? null : body.justificacionBloqueo.trim(),
    sesiones: body.sesiones.map(s => ({ diaSemana: s.diaSemana, horaInicio: hora(s.horaInicio), horaFin: hora(s.horaFin) })),
  };
}
function exigirCarreraDeSuVersion(cand) {
  const duena = carrera(version(cand.versionId).carreraId);
  if (!cand.carreraIds.includes(duena.id)) badRequest(`La clase debe incluir ${corta(duena)}, que es la carrera de su versión.`);
}
const sesionesNuevas = sesiones => sesiones.map(s => ({ ...s, id: newId(), fechaCreacion: now(), fechaActualizacion: now() }));

// ---------- Borrado de materias y carreras (BorradoService) ----------

const describirClase = clase => {
  const v = version(clase.versionId);
  return `${materia(clase.materiaId).nombre}, grupo ${clase.grupo.numero} · ${corta(carrera(v.carreraId))} · versión `
    + `${v.numeroVersion} · ${periodo(v.periodoId).nombre}`;
};
function describirConQuienMasLaVe(clase) {
  const duena = duenaDe(clase).id;
  const otras = clase.carreraIds.filter(id => id !== duena).map(id => corta(carrera(id))).sort();
  if (otras.length === 0) return describirClase(clase);
  return `${describirClase(clase)} · también la ${otras.length === 1 ? 've' : 'ven'} ${enumerar(otras)}`;
}
const ordenar = textos => [...textos].sort(porTexto);
function versionCerrada(clase) {
  const v = version(clase.versionId);
  return v.estado === 'BORRADOR' ? null
    : error('CLASE_EN_VERSION_CERRADA', `${describirClase(clase)}: la versión está ${FRASE[v.estado]} y conserva sus clases.`);
}
function impedimentosDeLasQueSeBorran(me, clases) {
  return [...clases].sort((a, b) => porTexto(describirClase(a), describirClase(b))).flatMap(clase => {
    // Solo el coordinador de la carrera dueña borra sus clases (el administrador tampoco).
    const duena = duenaDe(clase);
    if (!mismaCarrera(me, duena)) {
      return [error('CLASE_DE_OTRA_CARRERA', `${describirClase(clase)}: solo la puede borrar el coordinador de ${duena.nombre}.`)];
    }
    return [versionCerrada(clase)].filter(Boolean);
  });
}
function planMateria(me, m) {
  const clases = db.clases.filter(clase => clase.materiaId === m.id);
  return {
    seBorran: ordenar(clases.map(describirConQuienMasLaVe)), seQuitan: [], materiasExternas: [],
    impedimentos: impedimentosDeLasQueSeBorran(me, clases),
  };
}
function planCarrera(me, c) {
  const deLaCarrera = db.clases.filter(clase => clase.carreraIds.includes(c.id));
  const suyas = deLaCarrera.filter(clase => duenaDe(clase).id === c.id);
  const compartidas = deLaCarrera.filter(clase => duenaDe(clase).id !== c.id);
  const impedimentos = [
    ...impedimentosDeLasQueSeBorran(me, suyas),
    ...[...compartidas].sort((a, b) => porTexto(describirClase(a), describirClase(b))).map(versionCerrada).filter(Boolean),
  ];
  return {
    seBorran: ordenar(suyas.map(describirConQuienMasLaVe)),
    seQuitan: ordenar(compartidas.map(describirClase)),
    materiasExternas: ordenar(db.ofertas.filter(o => o.carreraId === c.id).map(o => `${o.materia} · ${periodo(o.periodoId).nombre}`)),
    impedimentos,
  };
}

// ---------- Exportación a Sala Docente ----------

function validarExportacion(v) {
  const p = periodo(v.periodoId);
  const clases = db.clases.filter(clase => clase.versionId === v.id);
  const mensajes = [];
  for (const clase of clases) {
    const m = materia(clase.materiaId);
    const d = clase.docenteId ? docente(clase.docenteId) : null;
    if (!d) mensajes.push(error('SIN_DOCENTE', `${m.nombre}, grupo ${clase.grupo.numero}: no tiene docente asignado.`));
    else if (!disponible(d, p)) {
      mensajes.push(error('DOCENTE_NO_DISPONIBLE', `${m.nombre}, grupo ${clase.grupo.numero}: ${nombreDocente(d)} no está disponible en ${p.nombre}.`));
    }
  }
  for (const clase of clases) {
    const bloqueo = bloqueoQueChoca(clase);
    if (!bloqueo) continue;
    const texto = `${materia(clase.materiaId).nombre}, grupo ${clase.grupo.numero}: ${mensajeDeBloqueo(docente(clase.docenteId), bloqueo)}`;
    mensajes.push(blank(clase.justificacionBloqueo)
      ? error('BLOQUEO_DOCENTE_EXTERNO', `${texto} Falta la justificación de la excepción.`)
      : advertencia('BLOQUEO_DOCENTE_EXTERNO', `${texto} Justificación: ${clase.justificacionBloqueo}`));
  }
  const porGrupo = new Map();
  for (const clase of clases) {
    const clave = `${clase.materiaId}-${clase.grupo.numero}`;
    const previo = porGrupo.get(clave) ?? { clase, minutos: 0 };
    previo.minutos += clase.sesiones.reduce((total, s) => total + duracion(s), 0);
    porGrupo.set(clave, previo);
  }
  for (const { clase, minutos: programados } of porGrupo.values()) {
    const m = materia(clase.materiaId);
    if (programados < m.horasSemanales * 60) {
      mensajes.push(error('HORAS_FALTANTES', `${m.nombre}, grupo ${clase.grupo.numero}: faltan horas (requeridas: `
        + `${m.horasSemanales}, programadas: ${programados / 60}).`));
    }
  }
  const laVersion = `La versión ${v.numeroVersion}`;
  const estado = v.estado === 'BORRADOR'
    ? [error('VERSION_EN_BORRADOR', `${laVersion} está en borrador. Ciérrala para exportarla: después ya no se podrá editar.`)]
    : ['APROBADA', 'RECHAZADA'].includes(v.estado)
      ? [error('VERSION_FINALIZADA', `${laVersion} ya está ${FRASE[v.estado]}. Para enviar cambios, crea una versión nueva.`)]
      : [];
  const todos = [...estado, ...mensajes];
  return { valido: !todos.some(item => item.severidad === 'ERROR'), mensajes: todos };
}

async function archivo(url, nombre) {
  const bytes = await (await fetch(url)).blob();
  return new Response(bytes, {
    status: 200,
    headers: { 'Content-Type': XLSX, 'Content-Disposition': `attachment; filename="${nombre}"` },
  });
}

// ---------- Versiones ----------

function crearVersionInicial(p, c, creador) {
  if (db.versiones.some(v => v.periodoId === p.id && v.carreraId === c.id)) return;
  db.versiones.push({
    id: newId(), numeroVersion: 1, estado: 'BORRADOR', observaciones: 'Versión inicial', carreraId: c.id, periodoId: p.id,
    usuarioId: creador.id, modificadoPorId: creador.id, fechaCreacion: now(), fechaActualizacion: now(),
  });
}
function explicarTransicion(v, destino) {
  const esta = `La versión ${v.numeroVersion} está ${FRASE[v.estado]}`;
  switch (v.estado) {
    case 'BORRADOR': return `${esta}: primero hay que cerrarla (pasarla a En revisión).`;
    case 'EN_REVISION': return destino === 'EXPORTADA'
      ? `${esta}: pasa a Exportada al descargar su Excel.` : `${esta}: solo se puede reabrir o exportar.`;
    case 'EXPORTADA': return `${esta}: solo se puede marcar como Aprobada o Rechazada.`;
    default: return `${esta} y ya no cambia de estado. Para corregirla, crea una versión nueva.`;
  }
}
function tocar(item, me) {
  item.fechaActualizacion = now();
  if (me && 'modificadoPorId' in item) item.modificadoPorId = me.id;
}

// ---------- Docentes ----------

const normalizarCedula = cedula => (blank(cedula) ? null : String(cedula).replace(/[\s-]+/g, '').toUpperCase() || null);
const cedulaLegible = cedula => cedula?.length === 14 ? `${cedula.slice(0, 3)}-${cedula.slice(3, 9)}-${cedula.slice(9)}` : cedula;
const CAMPOS_DOCENTE = [
  ['nombres', 'Faltan los nombres.'], ['apellidos', 'Faltan los apellidos.'],
  ['correoInstitucional', 'Falta el correo institucional.'], ['ultimoGradoAcad', 'Falta el último grado académico.'],
  ['estadoCivil', 'Falta el estado civil.'], ['sexo', 'Falta el sexo.'],
];
function exigirCedulaLibre(cedula, propioId) {
  if (cedula && db.docentes.some(d => d.cedula === cedula && d.id !== propioId)) {
    badRequest(`Ya existe un docente con la cédula ${cedulaLegible(cedula)}.`);
  }
}
function datosDocente(body) {
  return {
    nombres: body.nombres.trim(), apellidos: body.apellidos.trim(), correoInstitucional: body.correoInstitucional.trim(),
    cedula: normalizarCedula(body.cedula), telefono: blank(body.telefono) ? null : body.telefono,
    expDocente: body.expDocente ?? 0, expLaboral: body.expLaboral ?? 0, ultimoGradoAcad: body.ultimoGradoAcad,
    estadoCivil: body.estadoCivil, estadoCivilParaExcel: body.estadoCivil, domicilio: blank(body.domicilio) ? null : body.domicilio,
    sexo: body.sexo,
  };
}

// ---------- Ofertas externas ----------

function validarOferta(body, periodoId, carreraId, propiaId) {
  const faltan = [];
  if (blank(body?.materia)) faltan.push('Falta la materia.');
  if (blank(body?.facultad)) faltan.push('Falta la facultad.');
  if (!Array.isArray(body?.grupos)) faltan.push('Faltan los grupos.');
  if (faltan.length) invalid(faltan);
  if (body.grupos.length === 0) badRequest('Agrega al menos un grupo.');
  const numeros = new Set();
  for (const grupo of body.grupos) {
    const n = Number(grupo.numeroGrupo);
    if (!n || n < 1) invalid(['El grupo debe ser 1 o más.']);
    if (numeros.has(n)) badRequest(`El grupo ${n} está repetido.`);
    numeros.add(n);
    const sesiones = grupo.sesiones ?? [];
    if (sesiones.length === 0) badRequest(`El grupo ${n} no tiene horario.`);
    for (const s of sesiones) {
      if (blank(s.diaSemana) || blank(s.horaInicio) || blank(s.horaFin)) invalid(['Falta el día o la hora de alguna sesión.']);
      if (!(minutos(s.horaInicio) < minutos(s.horaFin))) badRequest(`En el grupo ${n}, la hora de inicio debe ser anterior a la de fin.`);
    }
    for (let i = 0; i < sesiones.length; i++) {
      for (let j = i + 1; j < sesiones.length; j++) {
        if (seCruzan(sesiones[i], sesiones[j])) badRequest(`En el grupo ${n}, dos sesiones se cruzan el ${dia(sesiones[i].diaSemana)}.`);
      }
    }
  }
  const nombre = body.materia.trim();
  if (db.ofertas.some(o => o.id !== propiaId && o.periodoId === periodoId && o.carreraId === carreraId
    && o.materia.trim().toLowerCase() === nombre.toLowerCase())) {
    badRequest(`Ya registraste ${nombre} en este semestre.`);
  }
}
const gruposDe = body => body.grupos.map(grupo => ({
  docente: blank(grupo.docente) ? null : grupo.docente.trim(), id: newId(), numeroGrupo: Number(grupo.numeroGrupo),
  sesiones: grupo.sesiones.map(s => ({ diaSemana: s.diaSemana, horaInicio: hora(s.horaInicio), horaFin: hora(s.horaFin) })),
}));

// ---------- Cuentas ----------

const ROLES = ['ADMINISTRADOR', 'DECANO', 'COORDINADOR'];
function aplicarCuenta(u, body, conPassword) {
  const faltan = [];
  if (blank(body?.nombreCompleto)) faltan.push('Falta el nombre completo.');
  if (blank(body?.correo)) faltan.push('Falta el correo.');
  else if (!/^[^@\s]+@[^@\s]+$/.test(body.correo)) faltan.push('El correo no es un correo válido.');
  if (!ROLES.includes(body?.rol)) faltan.push('Falta el rol.');
  if (conPassword && body.password && (body.password.length < 6 || body.password.length > 100)) {
    faltan.push('La contraseña debe tener entre 6 y 100 caracteres.');
  }
  if (faltan.length) invalid(faltan);
  const correo = body.correo.trim();
  if (db.usuarios.some(otro => otro.id !== u.id && otro.correo.toLowerCase() === correo.toLowerCase())) {
    badRequest('Ya existe un usuario con ese correo.');
  }
  u.nombreCompleto = body.nombreCompleto.trim();
  u.correo = correo;
  u.rol = body.rol;
  u.facultadId = null;
  u.codigoCarrera = null;
  if (body.rol === 'DECANO') {
    if (blank(body.facultadId)) badRequest('El decano debe tener una facultad.');
    u.facultadId = buscar(db.facultades, body.facultadId, 'Facultad no encontrada').id;
  }
  if (body.rol === 'COORDINADOR') {
    if (blank(body.codigoCarrera)) badRequest('El coordinador debe tener una carrera.');
    const semestre = db.carreras.find(c => c.codigo.toUpperCase() === body.codigoCarrera.trim().toUpperCase());
    if (!semestre) badRequest(`No existe una carrera con el código ${body.codigoCarrera}.`);
    u.codigoCarrera = semestre.codigo;
  }
  if (conPassword && body.password) u.password = body.password;
}
const esElUltimoAdministrador = () => db.usuarios.filter(u => u.rol === 'ADMINISTRADOR' && u.habilitada).length <= 1;

// ---------- Rutas ----------

const routes = [];
const route = (method, pattern, handler) => {
  const keys = [];
  const regex = new RegExp(`^${pattern.replace(/:(\w+)/g, (_, key) => {
    keys.push(key);
    return '([^/]+)';
  })}$`);
  routes.push({ method, regex, keys, handler });
};

// Sesión
route('GET', '/api/auth/me', ({ me }) => ok(usuarioDto(me)));

route('GET', '/api/metadata/enums', () => ok(db.enums));

// Facultades
route('GET', '/api/facultades', () => ok(db.facultades.map(f => ({ ...f }))));
route('GET', '/api/facultades/:id', ({ params }) => ok({ ...buscar(db.facultades, params.id, 'Facultad no encontrada') }));

// Carreras
route('GET', '/api/carreras', () => ok(db.carreras.map(carreraDto)));
route('GET', '/api/carreras/:id', ({ params }) => ok(carreraDto(buscar(db.carreras, params.id, 'Carrera no encontrada'))));
route('POST', '/api/carreras', ({ me, body }) => {
  requeridos(body, [['nombre', 'Falta el nombre.'], ['codigo', 'Falta el código.']]);
  exigirEditarSemestresDe(me, body.codigo);
  const semestre = Number(body.semestre) || null;
  if (db.carreras.some(c => c.semestre === semestre && (c.codigo.toUpperCase() === body.codigo.trim().toUpperCase()
    || c.nombre.toLowerCase() === body.nombre.trim().toLowerCase()))) integrity();
  const hermana = db.carreras.find(c => c.codigo.toUpperCase() === body.codigo.trim().toUpperCase() && c.facultadId);
  const nueva = {
    id: newId(), nombre: body.nombre.trim(), codigo: body.codigo.trim(), semestre, descripcion: body.descripcion ?? null,
    facultadId: body.facultad?.id ?? hermana?.facultadId ?? null, fechaCreacion: now(), fechaActualizacion: now(),
  };
  db.carreras.push(nueva);
  const activo = periodoActivo();
  if (activo) crearVersionInicial(activo, nueva, me);
  return ok(carreraDto(nueva));
});
route('PUT', '/api/carreras/:id', ({ me, body, params }) => {
  const c = buscar(db.carreras, params.id, 'Carrera no encontrada');
  requeridos(body, [['nombre', 'Falta el nombre.'], ['codigo', 'Falta el código.']]);
  exigirEditarSemestresDe(me, c.codigo);
  exigirEditarSemestresDe(me, body.codigo);
  const semestre = Number(body.semestre) || null;
  if (db.carreras.some(otra => otra.id !== c.id && otra.semestre === semestre
    && (otra.codigo.toUpperCase() === body.codigo.trim().toUpperCase() || otra.nombre.toLowerCase() === body.nombre.trim().toLowerCase()))) {
    integrity();
  }
  Object.assign(c, { nombre: body.nombre.trim(), codigo: body.codigo.trim(), semestre, descripcion: body.descripcion ?? null });
  tocar(c);
  return ok(carreraDto(c));
});
route('GET', '/api/carreras/:id/borrado', ({ me, params }) => {
  const c = buscar(db.carreras, params.id, 'Carrera no encontrada');
  exigirEditarSemestresDe(me, c.codigo);
  return ok(planCarrera(me, c));
});
route('DELETE', '/api/carreras/:id', ({ me, params }) => {
  const c = buscar(db.carreras, params.id, 'Carrera no encontrada');
  exigirEditarSemestresDe(me, c.codigo);
  const plan = planCarrera(me, c);
  if (plan.impedimentos.length) conflict(plan.impedimentos);
  db.clases = db.clases
    .filter(clase => duenaDe(clase).id !== c.id)
    .map(clase => ({ ...clase, carreraIds: clase.carreraIds.filter(id => id !== c.id) }));
  db.ofertas = db.ofertas.filter(o => o.carreraId !== c.id);
  db.materias.forEach(m => { m.carreraIds = m.carreraIds.filter(id => id !== c.id); });
  db.versiones = db.versiones.filter(v => v.carreraId !== c.id);
  db.carreras = db.carreras.filter(otra => otra.id !== c.id);
  return noContent();
});

// Materias
route('GET', '/api/materias', ({ query }) => {
  const nivel = query.get('nivelAcademico');
  const lista = nivel ? db.materias.filter(m => String(m.nivelAcademico) === nivel) : db.materias;
  return ok(lista.map(materiaDto));
});
route('GET', '/api/materias/:id', ({ params }) => ok(materiaDto(buscar(db.materias, params.id, 'Materia no encontrada'))));
const CAMPOS_MATERIA = [
  ['codigo', 'Falta el código.'], ['nombre', 'Falta el nombre.'], ['horasSemanales', 'Faltan las horas semanales.'],
  ['horasTotales', 'Faltan las horas totales.'], ['modalidadTentativa', 'Falta la modalidad tentativa.'],
  ['nivelAcademico', 'Falta el nivel académico.'],
];
const datosMateria = body => ({
  codigo: body.codigo.trim(), nombre: body.nombre.trim(), horasSemanales: Number(body.horasSemanales),
  horasTotales: Number(body.horasTotales), modalidadTentativa: body.modalidadTentativa, nivelAcademico: Number(body.nivelAcademico),
});
route('POST', '/api/materias', ({ body }) => {
  requeridos(body, CAMPOS_MATERIA);
  if (db.materias.some(m => m.codigo.toUpperCase() === body.codigo.trim().toUpperCase())) integrity();
  const nueva = { ...datosMateria(body), id: newId(), carreraIds: [], fechaCreacion: now(), fechaActualizacion: now() };
  db.materias.push(nueva);
  return ok(materiaDto(nueva));
});
route('PUT', '/api/materias/:id', ({ me, body, params }) => {
  const m = buscar(db.materias, params.id, 'Materia no encontrada');
  exigirEditarMateria(me, m);
  requeridos(body, CAMPOS_MATERIA);
  if (db.materias.some(otra => otra.id !== m.id && otra.codigo.toUpperCase() === body.codigo.trim().toUpperCase())) integrity();
  Object.assign(m, datosMateria(body));
  tocar(m);
  return ok(materiaDto(m));
});
route('GET', '/api/materias/:id/borrado', ({ me, params }) => {
  const m = buscar(db.materias, params.id, 'Materia no encontrada');
  exigirEditarMateria(me, m);
  return ok(planMateria(me, m));
});
route('DELETE', '/api/materias/:id', ({ me, params }) => {
  const m = buscar(db.materias, params.id, 'Materia no encontrada');
  exigirEditarMateria(me, m);
  const plan = planMateria(me, m);
  if (plan.impedimentos.length) conflict(plan.impedimentos);
  db.clases = db.clases.filter(clase => clase.materiaId !== m.id);
  db.materias = db.materias.filter(otra => otra.id !== m.id);
  return noContent();
});
const planDeEstudio = m => m.carreraIds.map(carrera).filter(Boolean)
  .sort((a, b) => a.codigo.localeCompare(b.codigo) || a.semestre - b.semestre).map(carreraDto);
route('GET', '/api/materias/:id/carreras', ({ params }) => ok(planDeEstudio(buscar(db.materias, params.id, 'Materia no encontrada'))));
route('PUT', '/api/materias/:id/carreras', ({ me, body, params }) => {
  const m = buscar(db.materias, params.id, 'Materia no encontrada');
  const pedidas = (body?.carreraIds ?? []).map(id => buscar(db.carreras, id, 'Carrera no encontrada'));
  if (me.rol === 'COORDINADOR') {
    if (pedidas.some(c => !mismaCarrera(me, c))) denied('Solo puedes vincular la materia al plan de tu carrera.');
    pedidas.push(...m.carreraIds.map(carrera).filter(c => c && !mismaCarrera(me, c)));
  }
  m.carreraIds = [...new Set(pedidas.map(c => c.id))];
  return ok(planDeEstudio(m));
});

// Docentes
route('GET', '/api/docentes', ctx => {
  let lista = db.docentes;
  if (ctx.me.codigoCarrera) {
    const deLaCarrera = new Set(db.clases
      .filter(clase => clase.docenteId && clase.carreraIds.map(carrera).some(c => mismaCarrera(ctx.me, c)))
      .map(clase => clase.docenteId));
    lista = [...db.docentes].sort(porApellidos).sort((a, b) => Number(!deLaCarrera.has(a.id)) - Number(!deLaCarrera.has(b.id)));
  }
  return ok(lista.map(d => docenteDto(d, ctx)));
});
route('GET', '/api/docentes/activos', ctx => {
  const periodoId = ctx.query.get('periodoId');
  const p = periodoId ? buscar(db.periodos, periodoId, 'PeriodoAcademico no encontrado') : periodoActivo();
  const lista = [...db.docentes].sort(porApellidos).filter(d => !p || disponible(d, p));
  return ok(lista.map(d => docenteDto(d, ctx)));
});
route('GET', '/api/docentes/:id', ctx => ok(docenteDto(buscar(db.docentes, ctx.params.id, 'Docente no encontrado'), ctx)));
route('POST', '/api/docentes', ctx => {
  const { body, query } = ctx;
  requeridos(body, CAMPOS_DOCENTE);
  const periodoId = query.get('periodoId');
  const p = periodoId ? buscar(db.periodos, periodoId, 'PeriodoAcademico no encontrado') : periodoActivo();
  const existente = db.docentes.find(d => d.correoInstitucional.toLowerCase() === body.correoInstitucional.trim().toLowerCase());
  if (existente) {
    const esta = !p || disponible(existente, p);
    const mensaje = !p ? `Ya existe ${nombreDocente(existente)} con ese correo.`
      : esta ? `Ya existe ${nombreDocente(existente)} con ese correo y ya está en ${p.nombre}.`
        : `Ya existe ${nombreDocente(existente)} con ese correo, pero no está en la lista de ${p.nombre}.`;
    conflict([{ codigo: 'DOCENTE_EXISTENTE', severidad: 'ERROR', mensaje, docenteId: existente.id, disponible: esta }]);
  }
  const datos = datosDocente(body);
  exigirCedulaLibre(datos.cedula, null);
  const nuevo = { ...datos, id: newId(), color: body.color ?? null, fechaCreacion: now(), fechaActualizacion: now() };
  db.docentes.push(nuevo);
  if (p) agregarAlPeriodo(nuevo, p);
  return ok(docenteDto(nuevo, ctx));
});
route('POST', '/api/docentes/:id/periodos/:periodoId', ({ params }) => {
  agregarAlPeriodo(buscar(db.docentes, params.id, 'Docente no encontrado'), buscar(db.periodos, params.periodoId, 'PeriodoAcademico no encontrado'));
  return noContent();
});
route('PUT', '/api/docentes/:id', ctx => {
  const d = buscar(db.docentes, ctx.params.id, 'Docente no encontrado');
  exigirEditarDocente(ctx, d);
  requeridos(ctx.body, CAMPOS_DOCENTE);
  const datos = datosDocente(ctx.body);
  if (db.docentes.some(otro => otro.id !== d.id && otro.correoInstitucional.toLowerCase() === datos.correoInstitucional.toLowerCase())) integrity();
  exigirCedulaLibre(datos.cedula, d.id);
  Object.assign(d, datos);
  tocar(d);
  return ok(docenteDto(d, ctx));
});
route('PUT', '/api/docentes/:id/color', ctx => {
  const d = buscar(db.docentes, ctx.params.id, 'Docente no encontrado');
  const color = ctx.body?.color ?? null;
  if (color != null && !/^#[0-9A-Fa-f]{6}$/.test(color)) invalid(['El color debe tener el formato #RRGGBB.']);
  d.color = color?.toUpperCase() ?? null;
  tocar(d);
  return ok(docenteDto(d, ctx));
});
route('DELETE', '/api/docentes/:id', ctx => {
  const d = buscar(db.docentes, ctx.params.id, 'Docente no encontrado');
  exigirEditarDocente(ctx, d);
  const clases = db.clases.filter(clase => clase.docenteId === d.id).length;
  if (clases > 0) {
    regla('DOCENTE_CON_CLASES', `El docente ${nombreDocente(d)} tiene ${clases === 1
      ? '1 clase programada. Bórrala o cámbiala primero.' : `${clases} clases programadas. Bórralas o cámbialas primero.`}`);
  }
  db.docentes = db.docentes.filter(otro => otro.id !== d.id);
  db.bloqueos = db.bloqueos.filter(b => b.docenteId !== d.id);
  Object.keys(db.docentesPeriodo).forEach(id => { db.docentesPeriodo[id] = db.docentesPeriodo[id].filter(x => x !== d.id); });
  return noContent();
});

// Horarios bloqueados de un docente (da clases en otra carrera)
const CAMPOS_BLOQUEO = [['docenteId', 'Falta el docente.'], ['diaSemana', 'Falta el día.'],
  ['horaInicio', 'Falta la hora de inicio.'], ['horaFin', 'Falta la hora de fin.']];
function datosBloqueo(body) {
  requeridos(body, CAMPOS_BLOQUEO);
  buscar(db.docentes, body.docenteId, 'Docente no encontrado');
  if (!(minutos(body.horaInicio) < minutos(body.horaFin))) badRequest('La hora de inicio debe ser anterior a la de fin.');
  return {
    docenteId: body.docenteId, diaSemana: body.diaSemana, horaInicio: hora(body.horaInicio), horaFin: hora(body.horaFin),
    carreraOrigen: blank(body.carreraOrigen) ? null : body.carreraOrigen.trim(), observacion: blank(body.observacion) ? null : body.observacion.trim(),
  };
}
route('GET', '/api/bloqueos-docente-externo', ctx => {
  const docenteId = ctx.query.get('docenteId');
  return ok(db.bloqueos.filter(b => !docenteId || b.docenteId === docenteId).map(b => bloqueoDto(b)));
});
route('GET', '/api/bloqueos-docente-externo/:id', ctx => ok(bloqueoDto(buscar(db.bloqueos, ctx.params.id, 'Bloqueo no encontrado'))));
route('POST', '/api/bloqueos-docente-externo', ctx => {
  const nuevo = { ...datosBloqueo(ctx.body), id: newId(), fechaCreacion: now(), fechaActualizacion: now() };
  db.bloqueos.push(nuevo);
  return ok(bloqueoDto(nuevo));
});
route('PUT', '/api/bloqueos-docente-externo/:id', ctx => {
  const b = buscar(db.bloqueos, ctx.params.id, 'Bloqueo no encontrado');
  Object.assign(b, datosBloqueo(ctx.body));
  tocar(b);
  return ok(bloqueoDto(b));
});
route('DELETE', '/api/bloqueos-docente-externo/:id', ({ params }) => {
  buscar(db.bloqueos, params.id, 'Bloqueo no encontrado');
  db.bloqueos = db.bloqueos.filter(b => b.id !== params.id);
  return noContent();
});

// Períodos académicos
const periodosOrdenados = () => [...db.periodos].sort((a, b) => b.anio - a.anio || b.semestre - a.semestre);
route('GET', '/api/periodos-academicos', () => ok(periodosOrdenados().map(periodoDto)));
route('GET', '/api/periodos-academicos/activo', () => ok(periodoDto(periodoActivo() ?? notFound('No hay período académico activo.'))));
route('GET', '/api/periodos-academicos/docentes/plantilla', () => archivo(plantillaUrl, 'plantilla-docentes.xlsx'));
route('GET', '/api/periodos-academicos/:id', ({ params }) => ok(periodoDto(buscar(db.periodos, params.id, 'PeriodoAcademico no encontrado'))));
function datosPeriodo(body) {
  requeridos(body, [['anio', 'Falta el año.'], ['semestre', 'Falta el semestre.'], ['fechaInicio', 'Falta la fecha de inicio.'], ['fechaFin', 'Falta la fecha de fin.']]);
  const anio = Number(body.anio);
  const semestre = Number(body.semestre);
  if (anio < 2000 || anio > 2100) invalid([anio < 2000 ? 'El año debe ser 2000 o más.' : 'El año debe ser 2100 o menos.']);
  if (semestre < 1 || semestre > 2) invalid([semestre < 1 ? 'El semestre debe ser 1 o más.' : 'El semestre debe ser 2 o menos.']);
  if (body.fechaInicio > body.fechaFin) badRequest('La fecha de inicio no puede ser posterior a la de fin.');
  return { anio, semestre, fechaInicio: body.fechaInicio, fechaFin: body.fechaFin };
}
route('POST', '/api/periodos-academicos', ({ me, body }) => {
  const datos = datosPeriodo(body);
  const nombre = `Semestre ${datos.semestre === 1 ? 'I' : 'II'} - ${datos.anio}`;
  if (db.periodos.some(p => p.anio === datos.anio && p.semestre === datos.semestre)) regla('PERIODO_DUPLICADO', `Ya existe el período ${nombre}.`);
  const nuevo = { ...datos, id: newId(), nombre, listaDocentesImportada: false, fechaCreacion: now(), fechaActualizacion: now() };
  db.periodos.push(nuevo);
  db.carreras.forEach(c => crearVersionInicial(nuevo, c, me));
  return ok(periodoDto(nuevo));
});
route('PUT', '/api/periodos-academicos/:id', ({ body, params }) => {
  const p = buscar(db.periodos, params.id, 'PeriodoAcademico no encontrado');
  const datos = datosPeriodo(body);
  if (datos.anio !== p.anio || datos.semestre !== p.semestre) badRequest('El año y el semestre de un período no cambian.');
  Object.assign(p, { fechaInicio: datos.fechaInicio, fechaFin: datos.fechaFin });
  tocar(p);
  return ok(periodoDto(p));
});
route('DELETE', '/api/periodos-academicos/:id', ({ params }) => {
  const p = buscar(db.periodos, params.id, 'PeriodoAcademico no encontrado');
  if (db.configuracion.periodoActivoId === p.id) regla('PERIODO_ACTIVO', 'No se puede borrar el período activo.');
  const versiones = db.versiones.filter(v => v.periodoId === p.id);
  const conTrabajo = [...new Set(versiones
    .filter(v => v.numeroVersion !== 1 || db.clases.some(clase => clase.versionId === v.id))
    .map(v => corta(carrera(v.carreraId))))].sort();
  if (conTrabajo.length) {
    regla('PERIODO_CON_VERSIONES', `${p.nombre} ya tiene trabajo en los horarios de ${enumerar(conTrabajo)}. `
      + 'Solo se borra un período cuyas versiones 1 están vacías.');
  }
  if (db.ofertas.some(o => o.periodoId === p.id)) {
    regla('PERIODO_CON_MATERIAS_EXTERNAS', `${p.nombre} tiene materias externas registradas. Bórralas antes de borrar el período.`);
  }
  db.versiones = db.versiones.filter(v => v.periodoId !== p.id);
  delete db.docentesPeriodo[p.id];
  db.periodos = db.periodos.filter(otro => otro.id !== p.id);
  return noContent();
});
route('PUT', '/api/periodos-academicos/:id/docentes/:docenteId', ({ body, params }) => {
  const p = buscar(db.periodos, params.id, 'PeriodoAcademico no encontrado');
  const d = buscar(db.docentes, params.docenteId, 'Docente no encontrado');
  if (typeof body?.disponible !== 'boolean') invalid(['Falta la disponibilidad.']);
  if (!p.listaDocentesImportada) {
    if (body.disponible) return noContent();
    db.docentesPeriodo[p.id] = db.docentes.filter(otro => otro.id !== d.id).map(otro => otro.id);
    p.listaDocentesImportada = true;
    return noContent();
  }
  db.docentesPeriodo[p.id] = body.disponible
    ? [...new Set([...listaDelPeriodo(p), d.id])]
    : listaDelPeriodo(p).filter(id => id !== d.id);
  return noContent();
});
// En la demo no se lee el Excel: la vista previa trata la lista como si trajera a los mismos
// docentes de siempre, y confirmarla deja a todos disponibles en el período.
route('POST', '/api/periodos-academicos/:id/docentes/importar', ({ params, query, body }) => {
  const p = buscar(db.periodos, params.id, 'PeriodoAcademico no encontrado');
  if (!(body instanceof FormData) || !body.get('archivo')) badRequest('Adjunta el archivo con la lista de docentes.');
  const resumen = d => ({ id: d.id, nombreCompleto: nombreDocente(d), correoInstitucional: d.correoInstitucional });
  const confirmada = query.get('confirmar') === 'true';
  if (confirmada) {
    db.docentesPeriodo[p.id] = db.docentes.map(d => d.id);
    p.listaDocentesImportada = true;
    tocar(p);
  }
  return ok({
    periodo: p.nombre, confirmada, nuevos: [], actualizados: [], sinCambios: [...db.docentes].sort(porApellidos).map(resumen),
    noDisponibles: [], noDisponiblesConClases: [], errores: [],
  });
});

// Configuración
route('GET', '/api/configuracion', () => ok(configuracionDto()));
route('PUT', '/api/configuracion', ({ body }) => {
  const dias = Number(body?.diasAlertaEnviado);
  if (!Number.isInteger(dias) || dias < 1) invalid(['Los días de aviso deben ser 1 o más.']);
  db.configuracion.diasAlertaEnviado = dias;
  return ok(configuracionDto());
});
route('PUT', '/api/configuracion/periodo-activo', ({ body }) => {
  if (blank(body?.periodoAcademicoId)) invalid(['Falta el período académico.']);
  db.configuracion.periodoActivoId = buscar(db.periodos, body.periodoAcademicoId, 'PeriodoAcademico no encontrado').id;
  return ok(configuracionDto());
});

// Versiones del horario
route('GET', '/api/horario-versiones', ({ me, query }) => {
  const carreraId = query.get('carreraId');
  const periodoId = query.get('periodoId');
  let lista = db.versiones;
  if (periodoId) lista = lista.filter(v => v.periodoId === periodoId).sort((a, b) => b.numeroVersion - a.numeroVersion);
  if (carreraId) lista = lista.filter(v => v.carreraId === carreraId);
  return ok(lista.filter(v => puedeVer(me, carrera(v.carreraId))).map(versionDto));
});
route('GET', '/api/horario-versiones/:id', ({ me, params }) => {
  const v = buscar(db.versiones, params.id, 'HorarioVersion no encontrada');
  exigirVer(me, carrera(v.carreraId));
  return ok(versionDto(v));
});
function cambiarEstado(me, v, destino) {
  exigirEditar(me, carrera(v.carreraId));
  if (!FRASE[destino]) invalid(['Falta el estado.']);
  if (destino === v.estado) return v;
  if (!SIGUIENTES[v.estado].includes(destino)) regla('TRANSICION_INVALIDA', explicarTransicion(v, destino));
  v.estado = destino;
  tocar(v, me);
  return v;
}
route('POST', '/api/horario-versiones/:id/estado', ({ me, body, params }) =>
  ok(versionDto(cambiarEstado(me, buscar(db.versiones, params.id, 'HorarioVersion no encontrada'), body?.estado))));
route('POST', '/api/horario-versiones/:id/cerrar', ({ me, params }) =>
  ok(versionDto(cambiarEstado(me, buscar(db.versiones, params.id, 'HorarioVersion no encontrada'), 'EN_REVISION'))));
route('PUT', '/api/horario-versiones/:id', ({ me, body, params }) => {
  const v = buscar(db.versiones, params.id, 'HorarioVersion no encontrada');
  exigirEditar(me, carrera(v.carreraId));
  if (!blank(body?.carreraId) && body.carreraId !== v.carreraId) badRequest('Una versión no cambia de carrera.');
  if (blank(body?.periodoAcademicoId) || body.periodoAcademicoId !== v.periodoId) badRequest('Una versión no cambia de período.');
  if (body.numeroVersion != null && body.numeroVersion !== v.numeroVersion) badRequest('Una versión no cambia de número.');
  if (body.estado && body.estado !== v.estado) cambiarEstado(me, v, body.estado);
  v.observaciones = body.observaciones ?? null;
  tocar(v, me);
  return ok(versionDto(v));
});
route('POST', '/api/horario-versiones/:id/duplicar', ({ me, params }) => {
  const origen = buscar(db.versiones, params.id, 'HorarioVersion no encontrada');
  exigirEditar(me, carrera(origen.carreraId));
  const ultima = Math.max(...db.versiones.filter(v => v.periodoId === origen.periodoId && v.carreraId === origen.carreraId)
    .map(v => v.numeroVersion));
  const nueva = {
    id: newId(), numeroVersion: ultima + 1, estado: 'BORRADOR', observaciones: `Duplicada desde version ${origen.numeroVersion}`,
    carreraId: origen.carreraId, periodoId: origen.periodoId, usuarioId: me.id, modificadoPorId: me.id,
    fechaCreacion: now(), fechaActualizacion: now(),
  };
  db.versiones.push(nueva);
  for (const clase of db.clases.filter(c => c.versionId === origen.id)) {
    db.clases.push({
      ...structuredClone(clase), id: newId(), versionId: nueva.id, fechaCreacion: now(), fechaActualizacion: now(),
      grupo: { ...clase.grupo, id: newId(), fechaCreacion: now(), fechaActualizacion: now() }, sesiones: sesionesNuevas(clase.sesiones),
    });
  }
  return ok(versionDto(nueva));
});
route('DELETE', '/api/horario-versiones/:id', ({ me, params }) => {
  const v = buscar(db.versiones, params.id, 'HorarioVersion no encontrada');
  exigirEditar(me, carrera(v.carreraId));
  const laVersion = `La versión ${v.numeroVersion}`;
  if (v.estado !== 'BORRADOR') regla('VERSION_NO_BORRABLE', `${laVersion} está ${FRASE[v.estado]}. Solo se borran las versiones en borrador.`);
  if (db.versiones.filter(otra => otra.periodoId === v.periodoId && otra.carreraId === v.carreraId).length <= 1) {
    regla('UNICA_VERSION', `${laVersion} es la única de ${corta(carrera(v.carreraId))} en ${periodo(v.periodoId).nombre} y no se puede borrar.`);
  }
  db.clases = db.clases.filter(clase => clase.versionId !== v.id);
  db.versiones = db.versiones.filter(otra => otra.id !== v.id);
  return noContent();
});

// Clases programadas
route('GET', '/api/clases-programadas', ctx => {
  const id = ctx.query.get('horarioVersionId');
  if (blank(id)) badRequest('Indica la versión del horario.');
  const v = buscar(db.versiones, id, 'HorarioVersion no encontrada');
  exigirVer(ctx.me, carrera(v.carreraId));
  return ok(clasesQueVe(v.periodoId, v.carreraId, v).map(clase => claseDto(clase, ctx)));
});
route('GET', '/api/clases-programadas/:id', ctx => {
  const clase = buscar(db.clases, ctx.params.id, 'ClaseProgramada no encontrada');
  if (!clase.carreraIds.some(id => puedeVer(ctx.me, carrera(id)))) denied('No tienes acceso a esta clase.');
  return ok(claseDto(clase, ctx));
});
function validar(body, existenteId) {
  const cand = construirClase(body);
  const bloqueo = (existenteId && bloqueoDeVersion(version(buscar(db.clases, existenteId, 'ClaseProgramada no encontrada').versionId)))
    || bloqueoDeVersion(version(cand.versionId));
  return bloqueo ? { valido: false, mensajes: [bloqueo] } : validarAsignacion(cand, existenteId);
}
route('POST', '/api/clases-programadas/validar', ({ body }) => ok(validar(body, null)));
route('PUT', '/api/clases-programadas/:id/validar', ({ body, params }) => ok(validar(body, params.id)));
route('POST', '/api/clases-programadas', ctx => {
  const { me } = ctx;
  const cand = construirClase(ctx.body);
  const v = version(cand.versionId);
  exigirEditar(me, carrera(v.carreraId));
  exigirCarreraDeSuVersion(cand);
  exigirEditable(v);
  const resultado = validarAsignacion(cand, null);
  if (!resultado.valido) conflict(resultado.mensajes);
  const fecha = now();
  const nueva = {
    ...cand, id: newId(), estado: 'REGISTRADO', ambiente: '', justificacionBloqueo: bloqueoQueChoca(cand) ? cand.justificacionBloqueo : null,
    grupo: { ...cand.grupo, id: newId(), fechaCreacion: fecha, fechaActualizacion: fecha }, sesiones: sesionesNuevas(cand.sesiones),
    creadoPorId: me.id, modificadoPorId: me.id, fechaModificacion: fecha, fechaCreacion: fecha, fechaActualizacion: fecha,
  };
  db.clases.push(nueva);
  return ok(claseDto(nueva, ctx));
});
route('PUT', '/api/clases-programadas/:id', ctx => {
  const { me, params } = ctx;
  const existente = buscar(db.clases, params.id, 'ClaseProgramada no encontrada');
  exigirEditarClase(me, existente);
  exigirEditable(version(existente.versionId));
  const cand = construirClase(ctx.body);
  if (cand.versionId !== existente.versionId) badRequest('Una clase no cambia de versión.');
  exigirCarreraDeSuVersion(cand);
  const resultado = validarAsignacion(cand, existente.id);
  if (!resultado.valido) conflict(resultado.mensajes);
  const fecha = now();
  Object.assign(existente, {
    docenteId: cand.docenteId, materiaId: cand.materiaId, carreraIds: cand.carreraIds, modalidadAsignada: cand.modalidadAsignada,
    observaciones: cand.observaciones, justificacionBloqueo: bloqueoQueChoca(cand) ? cand.justificacionBloqueo : null,
    grupo: { ...existente.grupo, ...cand.grupo, fechaActualizacion: fecha }, sesiones: sesionesNuevas(cand.sesiones),
    modificadoPorId: me.id, fechaModificacion: fecha, fechaActualizacion: fecha,
    estado: ['REGISTRADO', 'RECHAZADO'].includes(existente.estado) ? 'REGISTRADO' : 'MODIFICADO',
  });
  return ok(claseDto(existente, ctx));
});
route('DELETE', '/api/clases-programadas/:id', ({ me, params }) => {
  const clase = buscar(db.clases, params.id, 'ClaseProgramada no encontrada');
  exigirEditarClase(me, clase);
  exigirEditable(version(clase.versionId));
  db.clases = db.clases.filter(otra => otra.id !== clase.id);
  return noContent();
});

// Materias externas (de otras facultades)
route('GET', '/api/ofertas-externas', ({ me, query }) => {
  const c = buscar(db.carreras, query.get('carreraId'), 'Carrera no encontrada');
  exigirVer(me, c);
  return ok(db.ofertas
    .filter(o => o.periodoId === query.get('periodoId') && o.carreraId === c.id)
    .sort((a, b) => porTexto(a.materia, b.materia))
    .map(ofertaDto));
});
route('POST', '/api/ofertas-externas', ({ me, body }) => {
  requeridos(body, [['periodoAcademicoId', 'Falta el período académico.'], ['carreraId', 'Falta la carrera.']]);
  const p = buscar(db.periodos, body.periodoAcademicoId, 'PeriodoAcademico no encontrado');
  const c = buscar(db.carreras, body.carreraId, 'Carrera no encontrada');
  exigirEditar(me, c);
  validarOferta(body, p.id, c.id, null);
  const nueva = {
    id: newId(), periodoId: p.id, carreraId: c.id, materia: body.materia.trim(), codigo: blank(body.codigo) ? null : body.codigo.trim(),
    facultad: body.facultad.trim(), grupos: gruposDe(body), fechaCreacion: now(), fechaActualizacion: now(),
  };
  db.ofertas.push(nueva);
  return ok(ofertaDto(nueva));
});
route('PUT', '/api/ofertas-externas/:id', ({ me, body, params }) => {
  const o = buscar(db.ofertas, params.id, 'OfertaExterna no encontrada');
  exigirEditar(me, carrera(o.carreraId));
  validarOferta(body, o.periodoId, o.carreraId, o.id);
  Object.assign(o, {
    materia: body.materia.trim(), codigo: blank(body.codigo) ? null : body.codigo.trim(), facultad: body.facultad.trim(), grupos: gruposDe(body),
  });
  tocar(o);
  return ok(ofertaDto(o));
});
route('DELETE', '/api/ofertas-externas/:id', ({ me, params }) => {
  const o = buscar(db.ofertas, params.id, 'OfertaExterna no encontrada');
  exigirEditar(me, carrera(o.carreraId));
  db.ofertas = db.ofertas.filter(otra => otra.id !== o.id);
  return noContent();
});

// Exportación a Sala Docente y revisión
route('GET', '/api/exportaciones/:id/validacion', ({ me, params }) => {
  const v = buscar(db.versiones, params.id, 'HorarioVersion no encontrada');
  exigirVer(me, carrera(v.carreraId));
  return ok(validarExportacion(v));
});
route('GET', '/api/exportaciones/:id/archivo', async ({ me, params }) => {
  const v = buscar(db.versiones, params.id, 'HorarioVersion no encontrada');
  exigirEditar(me, carrera(v.carreraId));
  const validacion = validarExportacion(v);
  if (!validacion.valido) conflict(validacion.mensajes);
  const primera = v.estado === 'EN_REVISION';
  for (const clase of db.clases.filter(c => c.versionId === v.id)) {
    const enviar = primera ? clase.estado !== 'APROBADO' : ['REGISTRADO', 'MODIFICADO'].includes(clase.estado);
    if (enviar) {
      clase.estado = 'ENVIADO';
      clase.fechaActualizacion = now();
    }
  }
  if (primera) {
    v.estado = 'EXPORTADA';
    tocar(v, me);
  }
  return archivo(horarioUrl, 'documentoParaSalaDocente.xlsx');
});
// En la demo no se lee el Excel: la revisión aprueba las clases enviadas de las versiones
// exportadas de la carrera.
route('POST', '/api/exportaciones/importar-revision', ({ me, body }) => {
  if (!(body instanceof FormData) || !body.get('archivo')) badRequest('Adjunta el archivo con la revisión.');
  const exportadas = db.versiones.filter(v => v.estado === 'EXPORTADA' && mismaCarrera(me, carrera(v.carreraId)));
  if (exportadas.length === 0) {
    regla('REVISION_FUERA_DE_TIEMPO', 'No hay versiones exportadas de tu carrera. Solo se importa la revisión de una versión exportada.');
  }
  for (const clase of db.clases.filter(c => exportadas.some(v => v.id === c.versionId) && c.estado === 'ENVIADO')) {
    clase.estado = 'APROBADO';
    clase.fechaActualizacion = now();
  }
  return noContent();
});

// Notificaciones
route('GET', '/api/notificaciones', () => ok([...db.notificaciones]
  .sort((a, b) => b.fechaCreacion.localeCompare(a.fechaCreacion))));
route('PUT', '/api/notificaciones/:id/leer', ({ params }) => {
  const n = buscar(db.notificaciones, params.id, 'Notificación no encontrada');
  n.leida = true;
  tocar(n);
  return noContent();
});
route('POST', '/api/notificaciones/trigger', () => {
  const dias = db.configuracion.diasAlertaEnviado;
  const limite = new Date(Date.now() - dias * 86400000);
  const porCarrera = new Map();
  for (const clase of db.clases.filter(c => c.estado === 'ENVIADO' && new Date(c.fechaActualizacion) < limite)) {
    for (const c of clase.carreraIds.map(carrera).filter(Boolean)) porCarrera.set(c.nombre, (porCarrera.get(c.nombre) ?? 0) + 1);
  }
  for (const [nombre, cantidad] of porCarrera) {
    const mensaje = `Hay ${cantidad} clases de ${nombre} que llevan en estado ENVIADO más de ${dias} días. Te sugerimos contactar a la Sala de Docentes.`;
    if (!db.notificaciones.some(n => n.mensaje === mensaje && !n.leida)) {
      db.notificaciones.push({ id: newId(), mensaje, leida: false, fechaCreacion: now(), fechaActualizacion: now() });
    }
  }
  return new Response('Revisión forzada ejecutada con éxito.', { status: 200, headers: { 'Content-Type': 'text/plain' } });
});

// Cuentas (solo el administrador)
route('GET', '/api/usuarios', () => ok(db.usuarios.map(usuarioDto)));
route('GET', '/api/usuarios/:id', ({ params }) => ok(usuarioDto(buscar(db.usuarios, params.id, 'Usuario no encontrado'))));
route('POST', '/api/usuarios', ({ body }) => {
  const nueva = { id: newId(), habilitada: true, fechaCreacion: now(), fechaActualizacion: now() };
  if (blank(body?.password)) {
    aplicarCuenta(nueva, body, false);
    badRequest('La contraseña inicial es obligatoria.');
  }
  aplicarCuenta(nueva, body, true);
  db.usuarios.push(nueva);
  return ok(usuarioDto(nueva));
});
route('PUT', '/api/usuarios/:id', ({ body, params }) => {
  const u = buscar(db.usuarios, params.id, 'Usuario no encontrado');
  if (u.rol === 'ADMINISTRADOR' && u.habilitada && body?.rol !== 'ADMINISTRADOR' && esElUltimoAdministrador()) {
    regla('ULTIMO_ADMINISTRADOR', 'No puedes quitar el rol de administrador a la última cuenta de administrador habilitada.');
  }
  const copia = { ...u };
  aplicarCuenta(copia, body, true);
  Object.assign(u, copia);
  tocar(u);
  return ok(usuarioDto(u));
});
route('POST', '/api/usuarios/:id/desactivar', ({ me, params }) => {
  const u = buscar(db.usuarios, params.id, 'Usuario no encontrado');
  if (u.id === me.id) regla('CUENTA_PROPIA', 'No puedes desactivar tu propia cuenta.');
  if (u.rol === 'ADMINISTRADOR' && u.habilitada && esElUltimoAdministrador()) {
    regla('ULTIMO_ADMINISTRADOR', 'No puedes desactivar la última cuenta de administrador habilitada.');
  }
  u.habilitada = false;
  tocar(u);
  return ok(usuarioDto(u));
});
route('POST', '/api/usuarios/:id/activar', ({ params }) => {
  const u = buscar(db.usuarios, params.id, 'Usuario no encontrado');
  u.habilitada = true;
  tocar(u);
  return ok(usuarioDto(u));
});
route('DELETE', '/api/usuarios/:id', () =>
  regla('CUENTA_NO_BORRABLE', 'Las cuentas no se borran porque quedan en el historial de las versiones. Desactívala.'));

// Salones (el frontend todavía no los muestra)
route('GET', '/api/salones', () => ok(db.salones));
route('GET', '/api/salones/libres', () => ok(db.salones));

// ---------- Entrada ----------

function login(body) {
  const u = db.usuarios.find(item => item.correo.toLowerCase() === String(body?.correo ?? '').trim().toLowerCase());
  if (!u || body?.password !== (u.password ?? DEMO_PASSWORD)) {
    return json(401, { timestamp: now(), status: 401, error: 'No autorizado', detalles: ['El correo o la contraseña no son correctos.'] });
  }
  if (!u.habilitada) {
    return json(403, { timestamp: now(), status: 403, error: 'Acceso denegado', detalles: ['Tu cuenta está desactivada. Pide al administrador que la active.'] });
  }
  return ok({
    token: `demo.${u.id}`, tipo: 'Bearer', usuarioId: u.id, nombreCompleto: u.nombreCompleto, correo: u.correo, rol: u.rol,
    facultadId: u.facultadId ?? null, codigoCarrera: u.codigoCarrera ?? null,
  });
}

function parseBody(body) {
  if (body == null || body instanceof FormData) return body ?? null;
  try {
    return JSON.parse(body);
  } catch {
    return null;
  }
}

const abortError = () => new DOMException('La petición se canceló.', 'AbortError');
// Una pausa corta, como la de la red, que se corta si el frontend cancela la petición.
const pausa = signal => new Promise((resolve, reject) => {
  const onAbort = () => {
    clearTimeout(timer);
    reject(abortError());
  };
  const timer = setTimeout(() => {
    signal?.removeEventListener('abort', onAbort);
    resolve();
  }, 60 + Math.random() * 120);
  signal?.addEventListener('abort', onAbort, { once: true });
});

/** Responde como lo haría SistemaHorarios a una petición del frontend. */
export async function mockFetch(url, { method = 'GET', headers, body, signal } = {}) {
  if (signal?.aborted) throw abortError();
  await pausa(signal);
  const path = url.pathname;
  const data = parseBody(body);
  method = method.toUpperCase();

  if (method === 'POST' && path === '/api/auth/login') return login(data);

  const token = new Headers(headers).get('Authorization')?.replace(/^Bearer\s+demo\./, '');
  const me = token ? db.usuarios.find(u => u.id === token && u.habilitada) : null;
  if (!me) return new Response(null, { status: 401 });

  try {
    guard(method, path, me);
    for (const { method: verbo, regex, keys, handler } of routes) {
      const match = verbo === method && path.match(regex);
      if (!match) continue;
      const params = Object.fromEntries(keys.map((key, i) => [key, decodeURIComponent(match[i + 1])]));
      const response = await handler({ me, params, query: url.searchParams, body: data, method, path });
      save();
      return response;
    }
    return json(404, { timestamp: isoUtc(), status: 404, error: 'Not Found', path });
  } catch (thrown) {
    if (thrown instanceof HttpError) return thrown.response;
    console.error('Demo: error inesperado en', method, path, thrown);
    return json(500, { timestamp: now(), status: 500, error: 'Error interno', detalles: ['Algo falló en la demo.'] });
  }
}
