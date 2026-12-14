import { useState } from 'react';
import { X, Plus, CalendarX, Trash2, Link2 } from 'lucide-react';
import DroppableCell from './DroppableCell';
import { BRAND, EXTERNAL_BORDER, EXTERNAL_STRIPES, HOUR_HEIGHT, teacherColor, textoCompartida, textoUltimaEdicion, VERSION_COLORS } from '../schedule';
import { useEnums } from '../enums';

// Colores de cada estado de clase en el bloque agrupado: presentación, no datos del backend.
const CLASS_STATE_STYLES = {
  APROBADO: { background: 'bg-[#CCF1CC]', text: 'text-emerald-900' },
  RECHAZADO: { background: 'bg-[#D32F2F]', text: 'text-white' },
  ENVIADO: { background: 'bg-[#66D19B]', text: 'text-emerald-900' },
  MODIFICADO: { background: 'bg-[#004A9A]', text: 'text-white' },
};
const DEFAULT_CLASS_STYLE = { background: 'bg-[#009CA9]', text: 'text-white' };
// Una clase compartida se marca con el borde, no con el color: el color sigue diciendo docente o estado.
const SHARED_OUTLINE = { outline: '2px dashed rgba(255,255,255,0.85)', outlineOffset: '-3px' };
const DEFAULT_START_HOUR = 7;
const DEFAULT_END_HOUR = 22;

function classPreview(clase, session, { version: versionLabel, clase: claseLabel, modalidad: modalidadLabel }) {
  if (clase.externa) {
    return [
      clase.materia.nombre,
      `Grupo ${clase.grupo} · ${session.horaInicio} – ${session.horaFin}`,
      clase.docente,
      `Ofrecida por: ${clase.facultad}`,
      'No va en el Excel de Sala Docente.',
    ].filter(Boolean).join('\n');
  }
  const lines = [
    clase.materia.nombre,
    clase.docente,
    textoCompartida(clase),
    `${session.horaInicio} – ${session.horaFin} · Grupo ${clase.grupo} · ${modalidadLabel}`,
    clase.aula && `Aula: ${clase.aula}`,
    `Versión: ${versionLabel}`,
    clase.estado && `Clase: ${claseLabel.toLowerCase()}`,
    clase.estado === 'RECHAZADO' && clase.observaciones && `Observaciones: ${clase.observaciones}`,
    textoUltimaEdicion(clase),
  ];
  return lines.filter(Boolean).join('\n');
}

function textColor(hex) {
  const [red, green, blue] = hex.slice(1).match(/../g).map(channel => parseInt(channel, 16));
  return (red * 299 + green * 587 + blue * 114) / 1000 >= 152 ? '#1a2b33' : '#fff';
}

export default function MainGrid({ clases, onCellClick, onClassClick, onDeleteClass, onExternalClick, version, docenteId, canSchedule = true }) {
  const [activePopover, setActivePopover] = useState(null);
  const [preview, setPreview] = useState(null);
  const { opciones, etiqueta } = useEnums();
  const dias = opciones('diasSemana');
  const state = {
    label: etiqueta('estadosVersion', version?.estado ?? 'BORRADOR'),
    color: VERSION_COLORS[version?.estado] ?? BRAND,
  };
  const previewLabels = clase => clase.externa ? {} : ({
    version: state.label,
    clase: etiqueta('estadosClase', clase.estado),
    modalidad: etiqueta('modalidades', clase.modalidad),
  });
  const today = (new Date().getDay() + 6) % 7;
  const sessions = clases.flatMap(clase => clase.sesiones);
  const firstHour = Math.min(DEFAULT_START_HOUR, ...sessions.map(session => Number(session.horaInicio.slice(0, 2))));
  const endHour = Math.max(DEFAULT_END_HOUR, ...sessions.map(session => {
    const [hour, minute] = session.horaFin.split(':').map(Number);
    return hour + Number(minute > 0);
  }));
  const hours = Array.from({ length: endHour - firstHour }, (_, index) => firstHour + index);
  const isDimmed = clase => docenteId && clase.docenteObj?.id !== docenteId;
  const formatHour = (h) => {
    const ampm = h >= 12 ? 'pm' : 'am';
    const hour12 = h % 12 || 12;
    return `${hour12}:00 ${ampm}`;
  };

  function showPreview(event, session) {
    const rect = event.currentTarget.getBoundingClientRect();
    setPreview({
      text: classPreview(session.clase, session.sesion, previewLabels(session.clase)),
      left: Math.max(8, Math.min(rect.left, window.innerWidth - 248)),
      top: Math.max(8, Math.min(rect.bottom + 6, window.innerHeight - 192)),
    });
  }

  return (
    <main className="min-h-0 flex-1 overflow-auto bg-white" onScroll={() => setPreview(null)} onClick={() => setActivePopover(null)}>
      <div className="min-w-[680px]">
        <div className="sticky top-0 z-[25] flex shrink-0 border-b border-gray-200 bg-white" style={{ borderTop: `3px solid ${state.color}` }}>
          <div className="w-16 shrink-0 border-r border-gray-100" />
          {dias.map((day, index) => (
            <div key={day.valor} className="flex-1 py-2.5 text-center text-xs font-bold uppercase tracking-widest text-gray-500">
              <span title={day.etiqueta} className={`rounded-lg px-2 py-1 ${today === index ? 'bg-[#009ca9] text-white' : ''}`}>{day.etiqueta.slice(0, 3)}</span>
            </div>
          ))}
        </div>
        <div className="relative flex">
          <div className="w-16 shrink-0 border-r border-gray-100">
            {hours.map(hour => (
              <div key={hour} className="pr-2 text-right" style={{ height: HOUR_HEIGHT }}>
                <span className="font-mono text-[10px] text-gray-500">{formatHour(hour)}</span>
              </div>
            ))}
          </div>
          <div className="relative flex flex-1">
            {dias.map((day, index) => (
              <div key={day.valor} className={`relative flex-1 border-r border-gray-100 last:border-r-0 ${today === index ? 'bg-[#009ca9]/[0.035]' : ''}`}>
                {hours.map(hour => {
                  const time = `${String(hour).padStart(2, '0')}:00`;
                  const cellId = `${day.valor}-${time}`;
                  return <DroppableCell key={cellId} id={cellId} label={`${day.etiqueta} ${time}`} disabled={!canSchedule} onClick={() => onCellClick(day.valor, time)} />;
                })}
              </div>
            ))}
            {clases.length === 0 && (
              <div className="pointer-events-none absolute inset-x-0 top-24 z-10 flex flex-col items-center gap-3 text-center">
                <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-[#e8f6f7]">
                  <CalendarX size={28} className="text-[#009ca9]" />
                </div>
                <h2 className="text-sm font-semibold text-gray-600">Sin clases programadas</h2>
                {canSchedule && <p className="text-xs text-gray-500">Arrastra una materia para comenzar</p>}
              </div>
            )}

             {/* Overlaid Classes Container */}
             <div className="absolute inset-0 pointer-events-none flex">
               {dias.map((dayOption, dayIndex) => {
                 const day = dayOption.valor;
                 // 1. Extraer y aplanar sesiones para el día
                 const daySessions = [];
                 (clases || []).forEach(clase => {
                   (clase.sesiones || []).forEach(sesion => {
                     if (sesion.dia === day) {
                       const [startH, startM] = sesion.horaInicio.split(':').map(Number);
                       const [endH, endM] = sesion.horaFin.split(':').map(Number);
                       const startOffset = (startH - firstHour) + (startM / 60);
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
                        const top = group.start * HOUR_HEIGHT;
                        const height = (group.end - group.start) * HOUR_HEIGHT;
                        const isGroup = group.sessions.length > 1;
                        const groupId = `${day}-${idx}`;

                        if (!isGroup) {
                           const s = group.sessions[0];
                           const clase = s.clase;
                           if (clase.externa) {
                             return (
                               <div key={groupId} className="absolute left-1 right-1 z-10 transition-opacity pointer-events-auto"
                                 style={{ top: top + 2, height: Math.max(height - 4, 1), opacity: isDimmed(clase) ? 0.2 : 1 }}>
                                 <button
                                   type="button"
                                   className="absolute inset-0 flex w-full flex-col overflow-hidden rounded-lg p-1.5 text-left shadow-sm hover:brightness-95 focus-visible:ring-2 focus-visible:ring-[#009ca9]"
                                   style={{ background: EXTERNAL_STRIPES, color: '#1a2b33', border: EXTERNAL_BORDER }}
                                   aria-label={`${clase.materia.nombre}, grupo ${clase.grupo}, ofrecida por ${clase.facultad}, ${s.sesion.horaInicio} a ${s.sesion.horaFin}`}
                                   onMouseEnter={event => showPreview(event, s)}
                                   onMouseLeave={() => setPreview(null)}
                                   onFocus={event => showPreview(event, s)}
                                   onBlur={() => setPreview(null)}
                                   onKeyDown={event => { if (event.key === 'Escape') setPreview(null); }}
                                   onClick={event => {
                                     event.stopPropagation();
                                     setPreview(null);
                                     onExternalClick?.(clase.oferta);
                                   }}
                                 >
                                   <span className="line-clamp-2 text-[11px] font-bold leading-tight">{clase.materia.nombre}</span>
                                   <span className="truncate text-[10px]">Grupo {clase.grupo}</span>
                                   {height > 46 && <span className="truncate text-[10px] opacity-80">Ofrecida por: {clase.facultad}</span>}
                                 </button>
                               </div>
                             );
                           }
                           const fixed = clase.fija || clase.materia.esIntocable;
                           const color = fixed ? '#1a2b33' : teacherColor(clase.docenteObj);
                           const shared = clase.compartidaCon.length > 0;

                           return (
                             <div key={groupId} className="group absolute left-1 right-1 z-10 transition-opacity pointer-events-auto"
                               style={{ top: top + 2, height: Math.max(height - 4, 1), opacity: isDimmed(clase) ? 0.2 : 1 }}>
                             <button
                               type="button"
                               className={`absolute inset-0 flex w-full flex-col overflow-hidden rounded-lg p-1.5 pr-5 text-left shadow-sm hover:brightness-95 focus-visible:ring-2 focus-visible:ring-[#009ca9] ${clase.propia ? '' : 'cursor-default'}`}
                               style={{ backgroundColor: color, color: textColor(color), ...(shared && SHARED_OUTLINE) }}
                               aria-label={`${clase.materia.nombre}, ${clase.docente}, ${s.sesion.horaInicio} a ${s.sesion.horaFin}, ${state.label}${clase.propia ? '' : `, de ${clase.carreraDuena.nombre}, solo lectura`}`}
                               onMouseEnter={event => showPreview(event, s)}
                               onMouseLeave={() => setPreview(null)}
                               onFocus={event => showPreview(event, s)}
                               onBlur={() => setPreview(null)}
                               onKeyDown={event => { if (event.key === 'Escape') setPreview(null); }}
                               onClick={event => {
                                 event.stopPropagation();
                                 setPreview(null);
                                 if (canSchedule && !clase.fija && clase.propia) onClassClick(clase);
                               }}
                             >
                               {shared && <Link2 size={12} aria-hidden="true" className="absolute right-1 top-1" />}
                               <span className="line-clamp-2 text-[11px] font-bold leading-tight">{clase.materia.nombre}</span>
                               {height > 46 && <span className="truncate text-[10px] opacity-80">{clase.docente}</span>}
                               {height > 72 && (
                                 <span className="mt-auto flex w-full items-center justify-between gap-1 border-t border-current/25 pt-1 text-[9px] font-medium uppercase opacity-80">
                                   <span className="truncate">{state.label}</span>
                                   {fixed && <span className="rounded bg-white/15 px-1">Fijo</span>}
                                 </span>
                               )}
                             </button>
                             {canSchedule && !fixed && clase.propia && (
                               <button type="button" aria-label={`Eliminar ${clase.materia.nombre}`}
                                 className="absolute right-1 top-1 rounded bg-black/25 p-1 text-white opacity-0 hover:bg-black/50 focus-visible:opacity-100 group-hover:opacity-100"
                                 onClick={event => {
                                   event.stopPropagation();
                                   setPreview(null);
                                   onDeleteClass(clase.id);
                                 }}>
                                 <Trash2 size={11} />
                               </button>
                             )}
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
                              className="flex h-full w-full cursor-pointer flex-col overflow-hidden rounded-lg bg-[#009ca9] p-2 text-left text-white shadow-sm transition-opacity hover:brightness-95"
                              style={{ opacity: group.sessions.every(session => isDimmed(session.clase)) ? 0.2 : 1 }}
                              title={group.sessions.map(session => classPreview(session.clase, session.sesion, previewLabels(session.clase))).join("\n\n")}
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
                               <p className="mt-auto w-full truncate border-t border-white/25 pt-1 text-[9px] font-medium uppercase">{state.label}</p>
                            </div>

                            {/* Popover */}
                            {activePopover === groupId && (
                               <div 
                                 className={`absolute ${dayIndex >= 3 ? "right-[calc(100%+0.5rem)]" : "left-[calc(100%+0.5rem)]"} top-0 w-64 bg-white dark:bg-slate-800 rounded-xl shadow-xl border border-slate-200 dark:border-slate-700 z-[100] flex flex-col transition-colors`}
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
                                       if (s.clase.externa) {
                                         return (
                                           <button
                                             type="button"
                                             key={i}
                                             className="block w-full rounded-lg p-2.5 text-left shadow-sm hover:opacity-90"
                                             style={{ background: EXTERNAL_STRIPES, color: '#1a2b33', border: EXTERNAL_BORDER }}
                                             title={classPreview(s.clase, s.sesion, {})}
                                             aria-label={`${s.clase.materia.nombre}, grupo ${s.clase.grupo}, ofrecida por ${s.clase.facultad}, ${s.sesion.horaInicio} a ${s.sesion.horaFin}`}
                                             onClick={() => {
                                               setActivePopover(null);
                                               onExternalClick?.(s.clase.oferta);
                                             }}
                                           >
                                             <p className="text-xs font-bold truncate leading-tight">{s.clase.materia.nombre}</p>
                                             <p className="text-[11px] truncate mt-0.5">Grupo {s.clase.grupo}</p>
                                             <p className="text-[11px] truncate opacity-80">Ofrecida por: {s.clase.facultad}</p>
                                             <p className="mt-1.5 inline-block rounded border border-slate-400/40 bg-white/50 px-1.5 py-0.5 font-mono text-[10px]">
                                               {s.sesion.horaInicio.substring(0,5)} - {s.sesion.horaFin.substring(0,5)}
                                             </p>
                                           </button>
                                         );
                                       }
                                       const classStyle = s.clase.fija
                                         ? { background: 'bg-slate-700', text: 'text-slate-200' }
                                         : CLASS_STATE_STYLES[s.clase.estado] ?? DEFAULT_CLASS_STYLE;
                                       const pCustomBg = classStyle.background;
                                       const pCustomText = classStyle.text;
                                       const shared = s.clase.compartidaCon.length > 0;

                                       return (
                                         <div 
                                           key={i} 
                                           className={`group relative rounded-lg p-2.5 border border-transparent ${s.clase.propia ? 'cursor-pointer' : 'cursor-default'} transition-colors shadow-sm ${pCustomBg} ${pCustomText} hover:opacity-90`}
                                           style={shared ? SHARED_OUTLINE : undefined}
                                           title={[textoCompartida(s.clase), textoUltimaEdicion(s.clase)].filter(Boolean).join('\n') || undefined}
                                           role={s.clase.propia ? undefined : 'group'}
                                           aria-label={s.clase.propia ? undefined : `${s.clase.materia.nombre}, ${s.clase.docente}, de ${s.clase.carreraDuena.nombre}, solo lectura`}
                                           onClick={() => {
                                             if (canSchedule && !s.clase.fija && s.clase.propia) {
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
                                           {shared && <Link2 size={12} aria-hidden="true" className="absolute right-1 top-1" />}
                                           <p className={`text-xs font-bold truncate leading-tight ${shared ? 'pr-4' : ''}`}>{s.clase.materia.nombre}</p>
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
                                 {canSchedule && <div className="p-3 border-t border-slate-100 dark:border-slate-700 bg-slate-50 dark:bg-slate-800/80 rounded-b-xl transition-colors">
                                   <button 
                                      onClick={() => {
                                        const sH = Math.floor(group.start + firstHour).toString().padStart(2,'0');
                                        const sM = Math.round((group.start - Math.floor(group.start)) * 60).toString().padStart(2,'0');
                                        onCellClick(day, `${sH}:${sM}`);
                                        setActivePopover(null);
                                      }}
                                      className="w-full flex items-center justify-center gap-1.5 py-2.5 bg-white dark:bg-slate-700 border-2 border-teal-500 rounded-xl text-teal-600 dark:text-teal-400 font-bold text-xs hover:bg-teal-50 dark:hover:bg-slate-600 transition-colors shadow-sm"
                                   >
                                     <Plus className="w-4 h-4 stroke-[3]" /> Añadir clase en este bloque
                                   </button>
                                 </div>}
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
      {preview && (
        <div role="tooltip" className="pointer-events-none fixed z-40 w-60 whitespace-pre-line rounded-xl bg-[#1a2b33] px-3 py-2.5 text-xs leading-relaxed text-white shadow-xl"
          style={{ top: preview.top, left: preview.left }}>
          {preview.text}
        </div>
      )}
    </main>
  );
}
