export const BRAND = '#009CA9';
export const HOUR_HEIGHT = 64;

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
