import { useRef, useState } from 'react';
import { ChevronDown, Search } from 'lucide-react';
import { searchText, teacherColor } from '../schedule';

export default function ScheduleFilters({ versions, version, onVersionChange, docentes, colors, docenteId, onDocenteChange, onClear }) {
  const teacherMenu = useRef(null);
  const [query, setQuery] = useState('');
  const selected = docentes.find(docente => docente.id === docenteId);
  const current = version?.term;
  const years = [...new Set(versions.map(item => item.term.year).filter(Boolean))].sort((a, b) => b - a);
  const matches = docentes.filter(docente => searchText(`${docente.nombres} ${docente.apellidos}`).includes(searchText(query)));

  function selectTeacher(id) {
    onDocenteChange(id);
    teacherMenu.current.open = false;
    teacherMenu.current.querySelector('summary').focus();
  }

  function changeYear(year) {
    const candidates = versions.filter(item => item.term.year === year);
    onVersionChange((candidates.find(item => item.term.semester === current?.semester) ?? candidates[0]).id);
  }

  return (
    <div className="schedule-filters">
      <label className="flex items-center gap-2">
        Año
        <select className="schedule-select" value={current?.year || ''} onChange={event => changeYear(event.target.value)} disabled={!years.length}>
          {!current?.year && <option value="" disabled>—</option>}
          {years.map(year => <option key={year}>{year}</option>)}
        </select>
      </label>
      <div className="schedule-filter-divider" />
      <div className="flex items-center gap-2" role="group" aria-label="Semestre">
        <span>Semestre</span>
        {['1', '2'].map(semester => {
          const target = versions.find(item => item.term.year === current?.year && item.term.semester === semester);
          return (
            <button key={semester} type="button" className="semester-pill" aria-pressed={current?.semester === semester}
              disabled={!target} title={target ? undefined : 'No hay una versión registrada para este semestre'}
              onClick={() => onVersionChange(target.id)}>
              Semestre {semester === '1' ? 'I' : 'II'}
            </button>
          );
        })}
      </div>
      <div className="schedule-filter-divider" />
      <div className="flex items-center gap-2">
        <span>Docente</span>
        <details ref={teacherMenu} className="relative min-w-0" onToggle={event => {
          if (!event.currentTarget.open) setQuery('');
        }} onBlur={event => {
          if (!event.currentTarget.contains(event.relatedTarget)) event.currentTarget.open = false;
        }} onKeyDown={event => {
          if (event.key === 'Escape') selectTeacher(docenteId);
        }}>
          <summary className="schedule-select flex items-center gap-2 cursor-pointer">
            {selected && <span className="schedule-dot" style={{ backgroundColor: teacherColor(selected.id, colors) }} />}
            <span className="truncate max-w-40">{selected ? `${selected.nombres} ${selected.apellidos}` : 'Todos los docentes'}</span>
            <ChevronDown size={13} />
          </summary>
          <div className="schedule-dropdown">
            <label className="schedule-search mx-2 mt-2">
              <Search size={13} />
              <input placeholder="Buscar docente..." aria-label="Buscar docente en filtros" value={query} onChange={event => setQuery(event.target.value)} />
            </label>
            <div className="max-h-56 overflow-y-auto p-1.5">
              <button type="button" className="schedule-option" onClick={() => selectTeacher('')}>Todos los docentes</button>
              {matches.map(docente => (
                <button type="button" className="schedule-option" key={docente.id} onClick={() => selectTeacher(docente.id)}>
                  <span className="schedule-dot" style={{ backgroundColor: teacherColor(docente.id, colors) }} />
                  {docente.nombres} {docente.apellidos}
                </button>
              ))}
              {matches.length === 0 && <p className="px-3 py-2">Sin resultados</p>}
            </div>
          </div>
        </details>
      </div>
      <button type="button" className="ml-auto shrink-0 font-medium text-[#D32F2F] hover:underline" onClick={onClear}>Limpiar filtros</button>
    </div>
  );
}
