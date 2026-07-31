import React, { useState } from 'react';
import { X, Plus, CalendarX } from 'lucide-react';
import DroppableCell from './DroppableCell';

const DAYS = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];
const HOURS = Array.from({ length: 17 }, (_, i) => i + 6); // 6:00 to 22:00

export default function MainGrid({ clases, onCellClick, onClassClick }) {
  const [activePopover, setActivePopover] = useState(null);
  const formatHour = (h) => {
    const ampm = h >= 12 ? 'pm' : 'am';
    const hour12 = h > 12 ? h - 12 : h;
    return `${hour12}:00 ${ampm}`;
  };

  return (
    <main className="flex-1 bg-slate-50 dark:bg-slate-900 overflow-hidden flex flex-col relative z-0 transition-colors" onClick={() => setActivePopover(null)}>
      {/* Calendar Header */}
      <div className="flex border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900 shrink-0 pr-[15px] shadow-sm relative z-10 transition-colors">
        <div className="w-16 shrink-0 border-r border-slate-200 dark:border-slate-800"></div>
        {DAYS.map(day => (
          <div key={day} className="flex-1 py-3 text-center text-sm font-bold text-slate-700 dark:text-slate-200 border-r border-slate-100 dark:border-slate-800 last:border-r-0">
            {day}
          </div>
        ))}
      </div>

      {/* Calendar Body */}
      <div className="flex-1 overflow-y-auto relative bg-slate-50 dark:bg-slate-900 transition-colors">
        <div className="flex min-h-max">
          {/* Time Column */}
          <div className="w-16 shrink-0 bg-slate-50 dark:bg-slate-900 border-r border-slate-200 dark:border-slate-800 flex flex-col relative z-10 transition-colors">
            {HOURS.map(hour => (
              <div key={hour} className="h-20 border-b border-slate-100 dark:border-slate-800 flex items-start justify-center pt-2">
                <span className="text-xs text-slate-400 dark:text-slate-500 font-semibold">{formatHour(hour)}</span>
              </div>
            ))}
          </div>

          {/* Days Columns Grid */}
          <div className="flex-1 flex relative">
             {/* Background Grid Cells */}
             {DAYS.map(day => (
                <div key={day} className="flex-1 border-r border-slate-200 dark:border-slate-800 last:border-r-0 flex flex-col relative">
                  {HOURS.map(hour => {
                    const timeString = `${hour.toString().padStart(2, '0')}:00`;
                    const cellId = `${day}-${timeString}`;
                    return (
                      <DroppableCell 
                        key={cellId} 
                        id={cellId} 
                        onClick={() => onCellClick(day, timeString)}
                      />
                    );
                  })}
                </div>
             ))}

             {/* Empty State */}
             {(!clases || clases.length === 0) && (
               <div className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none z-20">
                 <div className="w-16 h-16 mb-4 rounded-full bg-white dark:bg-slate-800 flex items-center justify-center shadow-md border border-slate-200 dark:border-slate-700">
                   <CalendarX className="w-8 h-8 text-slate-400 dark:text-slate-500" />
                 </div>
                 <h2 className="text-xl font-bold text-slate-700 dark:text-slate-200 mb-2 bg-slate-50/80 dark:bg-slate-900/80 px-4 py-1 rounded-lg backdrop-blur-sm shadow-sm">
                   Sin clases programadas
                 </h2>
                 <p className="text-slate-500 dark:text-slate-400 text-center max-w-md bg-slate-50/80 dark:bg-slate-900/80 px-4 py-2 rounded-lg backdrop-blur-sm shadow-sm">
                   Arrastra una materia para comenzar
                 </p>
               </div>
             )}

             {/* Overlaid Classes Container */}
             <div className="absolute inset-0 pointer-events-none flex">
               {DAYS.map(day => {
                 // 1. Extraer y aplanar sesiones para el día
                 const daySessions = [];
                 (clases || []).forEach(clase => {
                   (clase.sesiones || []).forEach(sesion => {
                     if (sesion.dia === day) {
                       const [startH, startM] = sesion.horaInicio.split(':').map(Number);
                       const [endH, endM] = sesion.horaFin.split(':').map(Number);
                       const startOffset = (startH - 6) + (startM / 60);
                       const duration = (endH - startH) + ((endM - startM) / 60);
                       daySessions.push({
                         clase,
                         sesion,
                         startOffset,
                         endOffset: startOffset + duration,
                         duration
                       });
                     }
                   });
                 });

                 // 2. Ordenar por hora de inicio
                 daySessions.sort((a, b) => a.startOffset - b.startOffset);

                 // 3. Algoritmo de agrupación
                 const groups = [];
                 let currentGroup = null;

                 daySessions.forEach(session => {
                   if (!currentGroup) {
                     currentGroup = { sessions: [session], start: session.startOffset, end: session.endOffset };
                     groups.push(currentGroup);
                   } else {
                     // Solapamiento: Inicio B < Fin A
                     if (session.startOffset < currentGroup.end) {
                       currentGroup.sessions.push(session);
                       currentGroup.end = Math.max(currentGroup.end, session.endOffset);
                     } else {
                       currentGroup = { sessions: [session], start: session.startOffset, end: session.endOffset };
                       groups.push(currentGroup);
                     }
                   }
                 });

                 return (
                   <div key={`overlay-${day}`} className="flex-1 relative border-r border-transparent last:border-r-0">
                     {groups.map((group, idx) => {
                        const top = group.start * 80;
                        const height = (group.end - group.start) * 80;
                        const isGroup = group.sessions.length > 1;
                        const groupId = `${day}-${idx}`;

                        const formatTimeRange = (startOff, endOff) => {
                          const sH = Math.floor(startOff + 6);
                          const sM = Math.round((startOff - Math.floor(startOff)) * 60);
                          const eH = Math.floor(endOff + 6);
                          const eM = Math.round((endOff - Math.floor(endOff)) * 60);
                          return `${sH.toString().padStart(2,'0')}:${sM.toString().padStart(2,'0')} - ${eH.toString().padStart(2,'0')}:${eM.toString().padStart(2,'0')}`;
                        };

                        if (!isGroup) {
                           const s = group.sessions[0];
                           const clase = s.clase;
                           let customBg = '';
                           let customText = '';

                           if (clase.fija) {
                             customBg = 'bg-slate-700';
                             customText = 'text-slate-200';
                           } else if (clase.estado === 'APROBADO') {
                             customBg = 'bg-[#CCF1CC]';
                             customText = 'text-emerald-900';
                           } else if (clase.estado === 'RECHAZADO') {
                             customBg = 'bg-[#D32F2F]';
                             customText = 'text-white';
                           } else if (clase.estado === 'ENVIADO') {
                             customBg = 'bg-[#66D19B]';
                             customText = 'text-emerald-900';
                           } else if (clase.estado === 'MODIFICADO') {
                             customBg = 'bg-[#004A9A]';
                             customText = 'text-white';
                           } else { // REGISTRADO / BORRADOR
                             customBg = 'bg-[#009CA9]';
                             customText = 'text-white';
                           }

                           return (
                              <div 
                                key={groupId}
                                className={`group absolute left-1.5 right-1.5 rounded-xl border border-black/10 p-2.5 transition-all shadow-sm ${customBg} ${customText} cursor-pointer pointer-events-auto hover:shadow-lg hover:-translate-y-0.5`}
                                style={{ top: `${top}px`, height: `${height}px`, zIndex: 10 }}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  if (!clase.fija) {
                                    onClassClick(clase);
                                  }
                                }}
                              >
                                {clase.estado === 'RECHAZADO' && clase.observaciones && (
                                  <div className="absolute bottom-full left-1/2 -translate-x-1/2 mb-2 hidden group-hover:block z-50 w-56 bg-slate-900 text-white text-xs rounded-xl p-3 shadow-2xl border border-slate-700 pointer-events-none">
                                    <p className="font-bold text-rose-400 mb-1">Motivo de Rechazo:</p>
                                    <p className="whitespace-pre-wrap leading-relaxed opacity-90">{clase.observaciones}</p>
                                    <div className="absolute -bottom-1.5 left-1/2 -translate-x-1/2 w-3 h-3 bg-slate-900 rotate-45 border-r border-b border-slate-700"></div>
                                  </div>
                                )}
                                <p className="font-bold text-xs mb-1.5 truncate leading-tight tracking-tight">{clase.materia.nombre}</p>
                                <div className="flex flex-col gap-1">
                                  <p className="text-[11px] truncate font-semibold flex items-center">
                                    {clase.docente}
                                  </p>
                                  <div className="flex items-center justify-between mt-0.5">
                                    <p className="text-[10px] truncate opacity-90 font-medium">
                                      {clase.grupo} • {clase.modalidad}
                                    </p>
                                    {clase.aula && (
                                      <span className="text-xs font-black px-2 py-0.5 rounded-md border-2 shrink-0 ml-2 tracking-wide uppercase" style={{borderColor: 'rgba(255,255,255,0.4)', backgroundColor: 'rgba(0,0,0,0.15)', boxShadow: '0 2px 4px rgba(0,0,0,0.1)'}}>
                                        {clase.aula}
                                      </span>
                                    )}
                                  </div>
                                </div>
                              </div>
                           );
                        }

                        // Bloque Agrupado
                        const firstClase = group.sessions[0].clase;
                        
                        return (
                          <div 
                            key={groupId} 
                            className="absolute left-1.5 right-1.5 pointer-events-auto z-20"
                            style={{ top: `${top}px`, height: `${height}px` }}
                          >
                            <div 
                              className="w-full h-full bg-teal-500 rounded-xl p-2.5 cursor-pointer shadow-md text-white relative overflow-hidden flex flex-col hover:bg-teal-600 transition-colors border border-teal-600"
                              onClick={(e) => {
                                e.stopPropagation();
                                setActivePopover(activePopover === groupId ? null : groupId);
                              }}
                            >
                               <div className="absolute top-2 right-2 bg-teal-400/80 text-white text-[10px] font-bold w-5 h-5 rounded-full flex items-center justify-center shadow-sm">
                                 {group.sessions.length}
                               </div>
                               <p className="font-bold text-xs mb-1.5 truncate pr-6">{firstClase.materia.nombre}</p>
                               <p className="text-[11px] text-teal-50/90 truncate">{firstClase.docente}</p>
                               <p className="text-[10px] text-teal-100 font-mono mt-auto truncate">
                                 {formatTimeRange(group.start, group.end)}
                               </p>
                            </div>

                            {/* Popover */}
                            {activePopover === groupId && (
                               <div 
                                 className="absolute left-[calc(100%+0.5rem)] top-0 w-64 bg-white dark:bg-slate-800 rounded-xl shadow-xl border border-slate-200 dark:border-slate-700 z-[100] flex flex-col transition-colors"
                                 onClick={e => e.stopPropagation()}
                               >
                                 <div className="p-3 border-b border-slate-100 dark:border-slate-700 flex justify-between items-center bg-slate-50 dark:bg-slate-800/80 rounded-t-xl transition-colors">
                                   <span className="text-sm font-bold text-slate-800 dark:text-slate-200">{group.sessions.length} clases en este bloque</span>
                                   <button onClick={() => setActivePopover(null)} className="text-slate-400 hover:text-slate-600 dark:hover:text-slate-200 p-1 bg-white dark:bg-slate-700 rounded-md shadow-sm border border-slate-200 dark:border-slate-600">
                                     <X className="w-3.5 h-3.5" />
                                   </button>
                                 </div>
                                 <div className="p-2 flex-1 space-y-2 bg-white dark:bg-slate-800 transition-colors">
                                    {group.sessions.map((s, i) => {
                                       let pCustomBg = '';
                                       let pCustomText = '';
                                       
                                       if (s.clase.fija) {
                                         pCustomBg = 'bg-slate-700';
                                         pCustomText = 'text-slate-200';
                                       } else if (s.clase.estado === 'APROBADO') {
                                         pCustomBg = 'bg-[#CCF1CC]';
                                         pCustomText = 'text-emerald-900';
                                       } else if (s.clase.estado === 'RECHAZADO') {
                                         pCustomBg = 'bg-[#D32F2F]';
                                         pCustomText = 'text-white';
                                       } else if (s.clase.estado === 'ENVIADO') {
                                         pCustomBg = 'bg-[#66D19B]';
                                         pCustomText = 'text-emerald-900';
                                       } else if (s.clase.estado === 'MODIFICADO') {
                                         pCustomBg = 'bg-[#004A9A]';
                                         pCustomText = 'text-white';
                                       } else {
                                         pCustomBg = 'bg-[#009CA9]';
                                         pCustomText = 'text-white';
                                       }

                                       return (
                                         <div 
                                           key={i} 
                                           className={`group relative rounded-lg p-2.5 border border-transparent cursor-pointer transition-colors shadow-sm ${pCustomBg} ${pCustomText} hover:opacity-90`}
                                           onClick={() => {
                                             if (!s.clase.fija) {
                                                setActivePopover(null);
                                                onClassClick(s.clase);
                                             }
                                           }}
                                         >
                                           {s.clase.estado === 'RECHAZADO' && s.clase.observaciones && (
                                             <div className="absolute bottom-full left-1/2 -translate-x-1/2 mb-2 hidden group-hover:block z-50 w-48 bg-slate-900 text-white text-xs rounded-xl p-3 shadow-2xl border border-slate-700 pointer-events-none">
                                               <p className="font-bold text-rose-400 mb-1">Motivo de Rechazo:</p>
                                               <p className="whitespace-pre-wrap leading-relaxed opacity-90">{s.clase.observaciones}</p>
                                               <div className="absolute -bottom-1.5 left-1/2 -translate-x-1/2 w-3 h-3 bg-slate-900 rotate-45 border-r border-b border-slate-700"></div>
                                             </div>
                                           )}
                                           <p className="text-xs font-bold truncate leading-tight">{s.clase.materia.nombre}</p>
                                           <p className="text-[11px] truncate mt-0.5 opacity-90">{s.clase.docente}</p>
                                           <div className="flex items-center gap-2 mt-1.5">
                                             <p className="text-[10px] font-mono inline-block px-1.5 py-0.5 rounded border border-white/20 bg-black/10">
                                               {s.sesion.horaInicio.substring(0,5)} - {s.sesion.horaFin.substring(0,5)}
                                             </p>
                                             {s.clase.aula && (
                                               <span className="text-xs font-black inline-block px-2 py-0.5 rounded-md border-2 tracking-wide uppercase shadow-sm ml-auto" style={{borderColor: 'rgba(255,255,255,0.3)', backgroundColor: 'rgba(0,0,0,0.12)'}}>
                                                 {s.clase.aula}
                                               </span>
                                             )}
                                           </div>
                                         </div>
                                       );
                                    })}
                                 </div>
                                 <div className="p-3 border-t border-slate-100 dark:border-slate-700 bg-slate-50 dark:bg-slate-800/80 rounded-b-xl transition-colors">
                                   <button 
                                      onClick={() => {
                                        const sH = Math.floor(group.start + 6).toString().padStart(2,'0');
                                        const sM = Math.round((group.start - Math.floor(group.start)) * 60).toString().padStart(2,'0');
                                        onCellClick(day, `${sH}:${sM}`);
                                        setActivePopover(null);
                                      }}
                                      className="w-full flex items-center justify-center gap-1.5 py-2.5 bg-white dark:bg-slate-700 border-2 border-teal-500 rounded-xl text-teal-600 dark:text-teal-400 font-bold text-xs hover:bg-teal-50 dark:hover:bg-slate-600 transition-colors shadow-sm"
                                   >
                                     <Plus className="w-4 h-4 stroke-[3]" /> Añadir clase en este bloque
                                   </button>
                                 </div>
                               </div>
                            )}
                          </div>
                        );
                     })}
                   </div>
                 );
               })}
             </div>
          </div>
        </div>
      </div>
    </main>
  );
}
