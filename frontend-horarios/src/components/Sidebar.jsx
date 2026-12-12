import { useState } from 'react';
import { Plus, BookOpen, Users, GraduationCap, Search } from 'lucide-react';
import DraggableSubjectCard from './DraggableSubjectCard';
import TeacherColor from './TeacherColor';
import { EXTERNAL_BORDER, EXTERNAL_STRIPES, searchText, teacherColor } from '../schedule';
import { useEnums } from '../enums';

const TABS = [
  { id: 'materias', label: 'Materias', singular: 'materia', Icon: BookOpen },
  { id: 'docentes', label: 'Docentes', singular: 'docente', Icon: Users },
  { id: 'carreras', label: 'Carreras', singular: 'carrera', Icon: GraduationCap },
];

// "Grupo 5", "Grupos 5 y 6", "Grupos 5, 6 y 7".
function textoGrupos(grupos) {
  const numeros = grupos.map(grupo => grupo.numeroGrupo).sort((a, b) => a - b);
  if (numeros.length === 1) return `Grupo ${numeros[0]}`;
  return `Grupos ${numeros.slice(0, -1).join(', ')} y ${numeros.at(-1)}`;
}

export default function Sidebar({
  materias, docentes, docentesDelPeriodo, isAdmin = false, carreras, onAddDocente, onEditDocente, onAddMateria,
  onEditMateria, onAddCarrera, onEditCarrera, onTeacherColor, canEdit = true, canSchedule = true,
  ofertasExternas = [], canEditOfertas = false, onAddOfertaExterna, onOpenOfertaExterna,
}) {
  const { etiqueta } = useEnums();
  const [activeTab, setActiveTab] = useState('materias');
  const [searchTerm, setSearchTerm] = useState('');
  const [showAllDocentes, setShowAllDocentes] = useState(false);
  const active = TABS.find(tab => tab.id === activeTab);
  const add = { materias: onAddMateria, docentes: onAddDocente, carreras: onAddCarrera }[activeTab];
  const filter = (list, getLabel) => list.filter(item => searchText(getLabel(item)).includes(searchText(searchTerm)));
  const filteredMaterias = filter(materias, materia => `${materia.nombre} ${materia.codigo}`);
  // El catálogo muestra a los del semestre. Sin la lista del período todavía, muestra a todos.
  const delSemestre = docente => !docentesDelPeriodo || docentesDelPeriodo.has(docente.id);
  const visibleDocentes = isAdmin && showAllDocentes ? docentes : docentes.filter(delSemestre);
  const filteredDocentes = filter(visibleDocentes, docente => `${docente.nombres} ${docente.apellidos} ${docente.ultimoGradoAcad ?? ''}`);
  const filteredCarreras = filter(carreras, carrera => `${carrera.nombre} ${carrera.codigo} ${carrera.semestre}`);
  const filteredOfertas = filter(ofertasExternas, oferta => `${oferta.materia} ${oferta.facultad}`);
  const count = { materias: filteredMaterias.length + filteredOfertas.length, docentes: filteredDocentes.length, carreras: filteredCarreras.length }[activeTab];
  const card = 'w-full rounded-xl bg-[#e8f6f7] p-3 text-left hover:bg-[#d5eef0]';

  return (
    <aside className="flex w-full shrink-0 flex-col overflow-hidden border-gray-200 bg-white max-md:max-h-52 max-md:border-b md:w-72 md:border-r">
      <div className="flex shrink-0 border-b border-gray-200">
        {TABS.map(({ id, label, Icon }) => (
          <button type="button" key={id} aria-pressed={activeTab === id}
            onClick={() => { setActiveTab(id); setSearchTerm(''); }}
            className="flex flex-1 items-center justify-center gap-1.5 border-b-2 border-transparent py-3 text-xs font-semibold text-gray-500 aria-pressed:border-[#009ca9] aria-pressed:text-[#009ca9]">
            <Icon size={12} /> {label}
          </button>
        ))}
      </div>
      <div className="shrink-0 space-y-2 p-3">
        {canEdit && <button type="button" onClick={add} className="schedule-action schedule-primary w-full"><Plus size={12} /> Añadir {activeTab === 'docentes' ? 'profesor' : active.singular}</button>}
        <label className="schedule-search">
          <Search size={13} />
          <input type="search" placeholder={`Buscar ${active.singular}…`} aria-label={`Buscar ${active.singular} en catálogo`} value={searchTerm} onChange={event => setSearchTerm(event.target.value)} />
        </label>
        {activeTab === 'docentes' && isAdmin && (
          <label className="flex items-center gap-2 text-xs text-gray-600">
            <input type="checkbox" checked={showAllDocentes} onChange={event => setShowAllDocentes(event.target.checked)} />
            Mostrar todos
          </label>
        )}
      </div>
      <div className="min-h-0 flex-1 space-y-2.5 overflow-y-auto px-3 pb-3">
        {count === 0 && <p className="py-4 text-center text-xs text-gray-500">Sin resultados</p>}
        {activeTab === 'materias' && filteredMaterias.map(materia => (
          <DraggableSubjectCard key={materia.id} materia={materia} canDrag={canSchedule} onEdit={canEdit ? () => onEditMateria(materia) : undefined} />
        ))}
        {activeTab === 'materias' && (
          <div className="space-y-2.5 pt-2">
            <div className="flex items-center justify-between gap-2">
              <h3 className="text-[10px] font-bold uppercase tracking-wide text-gray-500">Materias externas</h3>
              {canEditOfertas && (
                <button type="button" onClick={onAddOfertaExterna} className="schedule-action border border-gray-200 text-[11px]">
                  <Plus size={11} /> Añadir materia externa
                </button>
              )}
            </div>
            {ofertasExternas.length === 0 && <p className="text-xs text-gray-500">Sin materias externas en este semestre.</p>}
            {filteredOfertas.map(oferta => (
              <button type="button" key={oferta.id} onClick={() => onOpenOfertaExterna(oferta)}
                className="w-full rounded-xl p-3 text-left text-[#1a2b33] hover:brightness-95"
                style={{ background: EXTERNAL_STRIPES, border: EXTERNAL_BORDER }}>
                {oferta.codigo && <p className="font-mono text-[10px] text-gray-600">{oferta.codigo}</p>}
                <p className="text-xs font-semibold">{oferta.materia}</p>
                <p className="mt-0.5 text-[10px] text-gray-600">Ofrecida por: {oferta.facultad}</p>
                <p className="text-[10px] text-gray-600">{textoGrupos(oferta.grupos)}</p>
              </button>
            ))}
          </div>
        )}
        {activeTab === 'docentes' && filteredDocentes.map(docente => (
          <div className="relative" key={docente.id}>
            <button type="button" onClick={canEdit ? () => onEditDocente(docente) : undefined} className={`${card} pr-12`}>
              <p className="text-xs font-semibold">
                {docente.nombres} {docente.apellidos}
                {!delSemestre(docente) && <span className="ml-1.5 rounded bg-gray-200 px-1.5 py-0.5 text-[10px] font-medium text-gray-600">No disponible</span>}
              </p>
              <p className="mt-0.5 text-[10px] text-gray-500">{etiqueta('gradosAcademicos', docente.ultimoGradoAcad)}</p>
            </button>
            {canEdit
              ? <TeacherColor label={`Color de ${docente.nombres} ${docente.apellidos}`}
                color={teacherColor(docente)} onChange={color => onTeacherColor(docente, color)} />
              : <span aria-hidden className="schedule-dot absolute right-4 top-1/2 -translate-y-1/2" style={{ backgroundColor: teacherColor(docente) }} />}
          </div>
        ))}
        {activeTab === 'carreras' && filteredCarreras.map(carrera => (
          <button type="button" key={carrera.id} onClick={canEdit ? () => onEditCarrera(carrera) : undefined} className={card}>
            <p className="font-mono text-[10px] text-gray-500">{carrera.codigo}</p>
            <p className="text-xs font-semibold">{carrera.nombre}</p>
            <p className="mt-0.5 text-[10px] text-gray-500">{Math.ceil(carrera.semestre / 2)}° año</p>
          </button>
        ))}
      </div>
    </aside>
  );
}
