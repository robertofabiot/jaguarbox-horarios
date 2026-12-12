export const BRAND = '#009CA9';
export const HOUR_HEIGHT = 64;
// Una materia externa se ve rayada en gris, para no confundirla con las clases de la carrera.
export const EXTERNAL_STRIPES = 'repeating-linear-gradient(135deg, #f1f5f9 0 6px, #e2e8f0 6px 12px)';
export const EXTERNAL_BORDER = '1px dashed #94a3b8';

export const VERSION_COLORS = {
  BORRADOR: BRAND,
  EN_REVISION: '#66D19B',
  EXPORTADA: '#52B788',
  APROBADA: '#CCF1CC',
  RECHAZADA: '#D32F2F',
};

const TEACHER_COLORS = [BRAND, '#F0A500', '#52B788', '#6C63FF', '#E63946', '#457B9D'];

// El color que se guardó para el docente o, si no tiene, uno calculado a partir de su id.
export function teacherColor(docente) {
  if (!docente?.id) return BRAND;
  const index = Array.from(docente.id).reduce((sum, character) => sum + character.charCodeAt(0), 0);
  return docente.color || TEACHER_COLORS[index % TEACHER_COLORS.length];
}

export function searchText(value) {
  return value.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

export function academicTerm(period) {
  return {
    year: period?.anio ? String(period.anio) : '',
    semester: period?.semestre ? String(period.semestre) : '',
  };
}

const FECHA_EDICION = new Intl.DateTimeFormat('es-NI', { dateStyle: 'medium', timeStyle: 'short' });

// "Última edición: Ana López · 11 dic 2026, 14:30". Vacío si no se sabe quién la cambió.
export function textoUltimaEdicion(clase) {
  const edicion = clase?.ultimaEdicion;
  if (!edicion?.nombre) return '';
  // El backend manda la fecha sin zona horaria: es la hora local del servidor.
  const fecha = edicion.fecha ? new Date(edicion.fecha) : null;
  const cuando = fecha && !Number.isNaN(fecha.getTime()) ? ` · ${FECHA_EDICION.format(fecha)}` : '';
  return `Última edición: ${edicion.nombre}${cuando}`;
}

// Con quién se comparte una clase y quién la creó. Vacío si la ve una sola carrera.
export function textoCompartida(clase) {
  if (clase.compartidaCon.length === 0) return '';
  const nombres = [...new Set(clase.compartidaCon.map(carrera => carrera.nombre))];
  const lista = nombres.length > 1 ? `${nombres.slice(0, -1).join(', ')} y ${nombres.at(-1)}` : nombres[0];
  const origen = clase.creadoPorNombre
    ? `creada por ${clase.creadoPorNombre} (${clase.carreraDuena.nombre})`
    : `de ${clase.carreraDuena.nombre}`;
  return `Compartida con ${lista} · ${origen}`;
}
