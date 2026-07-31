import React, { useState } from 'react';
import { Plus, BookOpen, Users, GraduationCap, Search } from 'lucide-react';
import DraggableSubjectCard from './DraggableSubjectCard';

export default function Sidebar({ materias, docentes, carreras, onAddDocente, onEditDocente, onAddMateria, onEditMateria, onAddCarrera, onEditCarrera }) {
  const [activeTab, setActiveTab] = useState('materias');
  const [searchTerm, setSearchTerm] = useState('');

  const getAddAction = () => {
    if (activeTab === 'materias') return onAddMateria;
    if (activeTab === 'docentes') return onAddDocente;
    if (activeTab === 'carreras') return onAddCarrera;
  };

  const getAddLabel = () => {
    if (activeTab === 'materias') return 'materia';
    if (activeTab === 'docentes') return 'docente';
    if (activeTab === 'carreras') return 'carrera';
  };

  const removeAccents = (str) => {
    return str ? str.normalize("NFD").replace(/[\u0300-\u036f]/g, "") : "";
  };

  const getFilteredData = (data, getSearchableText) => {
    if (!searchTerm) return data || [];
    const lowerTerm = removeAccents(searchTerm.toLowerCase());
    return (data || []).filter(item => {
      const text = removeAccents(getSearchableText(item).toLowerCase());
      return text.includes(lowerTerm);
    });
  };

  const filteredMaterias = getFilteredData(materias, m => `${m.nombre} ${m.codigo}`);
  const filteredDocentes = getFilteredData(docentes, d => `${d.nombres} ${d.apellidos} ${d.ultimoGradoAcad}`);
  const filteredCarreras = getFilteredData(carreras, c => `${c.nombre} ${c.codigo} ${c.semestre}`);

  // Limpiar buscador al cambiar de pestaña
  const handleTabChange = (tab) => {
    setActiveTab(tab);
    setSearchTerm('');
  };

  return (
    <aside className="w-80 shrink-0 bg-slate-50 dark:bg-slate-900 border-r border-slate-200 dark:border-slate-800 flex flex-col h-full z-10 relative transition-colors">
      <div className="flex bg-white dark:bg-slate-800 border-b border-slate-200 dark:border-slate-800 transition-colors">
        <button 
          onClick={() => handleTabChange('materias')}
          className={`flex-1 py-3.5 text-sm font-bold transition-all flex items-center justify-center border-b-[3px] ${activeTab === 'materias' ? 'border-teal-600 text-teal-600 dark:text-teal-400 bg-teal-50/30 dark:bg-teal-900/20' : 'border-transparent text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-700'}`}
        >
          <BookOpen className="w-4 h-4 mr-2" />
          Materias
        </button>
        <button 
          onClick={() => handleTabChange('docentes')}
          className={`flex-1 py-3.5 text-sm font-bold transition-all flex items-center justify-center border-b-[3px] ${activeTab === 'docentes' ? 'border-teal-600 text-teal-600 dark:text-teal-400 bg-teal-50/30 dark:bg-teal-900/20' : 'border-transparent text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-700'}`}
        >
          <Users className="w-4 h-4 mr-2" />
          Docentes
        </button>
        <button 
          onClick={() => handleTabChange('carreras')}
          className={`flex-1 py-3.5 text-sm font-bold transition-all flex items-center justify-center border-b-[3px] ${activeTab === 'carreras' ? 'border-teal-600 text-teal-600 dark:text-teal-400 bg-teal-50/30 dark:bg-teal-900/20' : 'border-transparent text-slate-500 dark:text-slate-400 hover:text-slate-700 dark:hover:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-700'}`}
        >
          <GraduationCap className="w-4 h-4 mr-2" />
          Carreras
        </button>
      </div>

      <div className="p-4 flex flex-col h-full overflow-hidden">
        <button 
          onClick={getAddAction()}
          className="w-full mb-4 py-2.5 bg-teal-600 text-white rounded-lg hover:bg-teal-700 flex items-center justify-center text-sm font-bold transition-all shadow-md hover:shadow-lg transform hover:-translate-y-px"
        >
          <Plus className="w-4 h-4 mr-2" />
          Añadir {getAddLabel()}
        </button>
        
        <div className="relative mb-4 shrink-0">
          <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
            <Search className="w-4 h-4 text-slate-400" />
          </div>
          <input
            type="text"
            placeholder={`Buscar ${getAddLabel()}...`}
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            className="w-full bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl pl-9 pr-4 py-2.5 text-sm text-slate-700 dark:text-slate-200 placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-teal-500/20 focus:border-teal-500 transition-all shadow-sm"
          />
        </div>

        <div className="flex-1 overflow-y-auto flex flex-col gap-3 custom-scrollbar pb-2">
          {activeTab === 'materias' && filteredMaterias.length > 0 && filteredMaterias.map(materia => (
            <DraggableSubjectCard 
              key={materia.id} 
              materia={materia} 
              onEdit={() => onEditMateria(materia)}
            />
          ))}
          {activeTab === 'materias' && filteredMaterias.length === 0 && (
             <div className="text-center text-sm text-slate-400 dark:text-slate-500 py-8 bg-white dark:bg-slate-800 rounded-xl border border-slate-200 dark:border-slate-700 border-dashed">
               No se encontraron materias
             </div>
          )}

          {activeTab === 'docentes' && (
             filteredDocentes.length > 0 ? (
               filteredDocentes.map(docente => (
                 <div 
                   key={docente.id}
                   onClick={() => onEditDocente(docente)}
                   className="flex items-center justify-between p-3.5 bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl shadow-sm hover:shadow-md hover:border-teal-300 dark:hover:border-teal-500 transition-all cursor-pointer group shrink-0"
                 >
                   <div className="flex flex-col">
                     <p className="text-sm font-semibold text-slate-700 dark:text-slate-200 leading-tight group-hover:text-teal-700 dark:group-hover:text-teal-400 transition-colors">
                       {docente.nombres} {docente.apellidos}
                     </p>
                     <p className="text-[11px] font-bold text-slate-400 dark:text-slate-500 mt-0.5 tracking-wider uppercase">{docente.ultimoGradoAcad}</p>
                   </div>
                 </div>
               ))
             ) : (
               <div className="text-center text-sm text-slate-400 dark:text-slate-500 py-8 bg-white dark:bg-slate-800 rounded-xl border border-slate-200 dark:border-slate-700 border-dashed">
                 No se encontraron docentes
               </div>
             )
          )}
          {activeTab === 'carreras' && (
             filteredCarreras.length > 0 ? (
               filteredCarreras.map(carrera => (
                 <div 
                   key={carrera.id}
                   onClick={() => onEditCarrera(carrera)}
                   className="flex items-center justify-between p-3.5 bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 rounded-xl shadow-sm hover:shadow-md hover:border-teal-300 dark:hover:border-teal-500 transition-all cursor-pointer group shrink-0"
                 >
                   <div className="flex flex-col">
                     <p className="text-sm font-semibold text-slate-700 dark:text-slate-200 leading-tight group-hover:text-teal-700 dark:group-hover:text-teal-400 transition-colors">
                       {carrera.nombre}
                     </p>
                     <p className="text-[11px] font-bold text-slate-400 dark:text-slate-500 mt-0.5 tracking-wider uppercase">Semestre {carrera.semestre} • {carrera.codigo}</p>
                   </div>
                 </div>
               ))
             ) : (
               <div className="text-center text-sm text-slate-400 dark:text-slate-500 py-8 bg-white dark:bg-slate-800 rounded-xl border border-slate-200 dark:border-slate-700 border-dashed">
                 No se encontraron carreras
               </div>
             )
          )}
        </div>
      </div>
    </aside>
  );
}
