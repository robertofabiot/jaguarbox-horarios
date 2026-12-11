export const BRAND = '#009CA9';
export const HOUR_HEIGHT = 64;

export const VERSION_STATES = {
  BORRADOR: { label: 'Borrador', color: BRAND },
  EN_REVISION: { label: 'En revisión', color: '#66D19B' },
  EXPORTADA: { label: 'Exportada', color: '#52B788' },
  APROBADA: { label: 'Aprobada', color: '#CCF1CC' },
  RECHAZADA: { label: 'Rechazada', color: '#D32F2F' },
};

const TEACHER_COLORS = [BRAND, '#F0A500', '#52B788', '#6C63FF', '#E63946', '#457B9D'];

export function teacherColor(id, colors) {
  if (!id) return BRAND;
  const index = Array.from(id).reduce((sum, character) => sum + character.charCodeAt(0), 0);
  return colors[id] || TEACHER_COLORS[index % TEACHER_COLORS.length];
}

export function searchText(value) {
  return value.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

export function academicTerm(period) {
  const label = period?.nombre ?? '';
  const year = label.match(/\b(?:19|20)\d{2}\b/)?.[0] ?? period?.fechaInicio?.slice(0, 4);
  const semester = searchText(label).match(/\bsemestre\s+(ii|i|[12])\b/)?.[1];
  return { year: year ?? '', semester: { i: '1', ii: '2' }[semester] ?? semester ?? '' };
}
