import os

file_path = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/components/MainGrid.jsx"
with open(file_path, "r") as f:
    content = f.read()

# Add imports for useState and icons
content = content.replace("import React from 'react';", "import React, { useState } from 'react';\nimport { X, Plus } from 'lucide-react';")

# Add activePopover state to MainGrid
content = content.replace("export default function MainGrid({ clases, onCellClick, onClassClick }) {", "export default function MainGrid({ clases, onCellClick, onClassClick }) {\n  const [activePopover, setActivePopover] = useState(null);")

# Find the part where overlays are rendered
old_overlay = """             {/* Overlaid Classes Container */}
             <div className="absolute inset-0 pointer-events-none flex">
               {DAYS.map(day => (
                 <div key={`overlay-${day}`} className="flex-1 relative border-r border-transparent last:border-r-0">
                   {(clases || []).map(clase => {
                       return (clase.sesiones || [])
                         .filter(s => s.dia === day)
                         .map((sesion, idx) => {
                            const [startH, startM] = sesion.horaInicio.split(':').map(Number);
                            const [endH, endM] = sesion.horaFin.split(':').map(Number);

                            const startOffset = (startH - 6) + (startM / 60);
                            const duration = (endH - startH) + ((endM - startM) / 60);

                            const top = startOffset * 80; // 80px = h-20 per hour
                            const height = duration * 80;

                            const bgColor = clase.fija 
                              ? 'bg-slate-700 border-slate-800 text-white shadow-md' 
                              : 'bg-teal-100/90 border-teal-200 text-teal-900 shadow-sm backdrop-blur-sm';
                            const textColor = clase.fija ? 'text-slate-200' : 'text-teal-700';

                            return (
                              <div 
                                key={`${clase.id}-${idx}`}
                                className={`absolute left-1.5 right-1.5 rounded-xl border p-2.5 overflow-hidden pointer-events-auto cursor-pointer transition-all hover:shadow-lg hover:-translate-y-0.5 group ${bgColor}`}
                                style={{ top: `${top}px`, height: `${height}px`, zIndex: 10 }}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  onClassClick(clase);
                                }}
                              >
                                <p className="font-bold text-xs mb-1.5 truncate leading-tight tracking-tight">{clase.materia.nombre}</p>
                                <div className="flex flex-col gap-1">
                                  <p className={`text-[11px] ${textColor} truncate font-semibold flex items-center`}>
                                    {clase.docente}
                                  </p>
                                  <p className={`text-[10px] ${textColor} truncate opacity-80 font-medium`}>
                                    {clase.grupo} • {clase.modalidad}
                                  </p>
                                </div>
                                <div className="absolute inset-0 bg-black opacity-0 group-hover:opacity-5 transition-opacity rounded-xl"></div>
                              </div>
                            );
                         });
                    })}
                 </div>
               ))}
             </div>"""

new_overlay = """             {/* Overlaid Classes Container */}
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
                           const bgColor = clase.fija 
                              ? 'bg-slate-700 border-slate-800 text-white shadow-md' 
                              : 'bg-teal-100/90 border-teal-200 text-teal-900 shadow-sm backdrop-blur-sm';
                           const textColor = clase.fija ? 'text-slate-200' : 'text-teal-700';

                           return (
                              <div 
                                key={groupId}
                                className={`absolute left-1.5 right-1.5 rounded-xl border p-2.5 overflow-hidden pointer-events-auto cursor-pointer transition-all hover:shadow-lg hover:-translate-y-0.5 group-hover ${bgColor}`}
                                style={{ top: `${top}px`, height: `${height}px`, zIndex: 10 }}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  onClassClick(clase);
                                }}
                              >
                                <p className="font-bold text-xs mb-1.5 truncate leading-tight tracking-tight">{clase.materia.nombre}</p>
                                <div className="flex flex-col gap-1">
                                  <p className={`text-[11px] ${textColor} truncate font-semibold flex items-center`}>
                                    {clase.docente}
                                  </p>
                                  <p className={`text-[10px] ${textColor} truncate opacity-80 font-medium`}>
                                    {clase.grupo} • {clase.modalidad}
                                  </p>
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
                                 className="absolute left-[calc(100%+0.5rem)] top-0 w-64 bg-white rounded-xl shadow-xl border border-slate-200 z-[100] flex flex-col"
                                 onClick={e => e.stopPropagation()}
                               >
                                 <div className="p-3 border-b border-slate-100 flex justify-between items-center bg-slate-50 rounded-t-xl">
                                   <span className="text-sm font-bold text-slate-800">{group.sessions.length} clases en este bloque</span>
                                   <button onClick={() => setActivePopover(null)} className="text-slate-400 hover:text-slate-600 p-1 bg-white rounded-md shadow-sm border border-slate-200">
                                     <X className="w-3.5 h-3.5" />
                                   </button>
                                 </div>
                                 <div className="p-2 flex-1 overflow-y-auto space-y-2 max-h-[300px] bg-white">
                                   {group.sessions.map((s, i) => (
                                     <div 
                                       key={i} 
                                       className="bg-[#f0f4f8] rounded-lg p-2.5 border border-transparent cursor-pointer hover:border-teal-300 hover:bg-teal-50 transition-colors shadow-sm"
                                       onClick={() => {
                                         setActivePopover(null);
                                         onClassClick(s.clase);
                                       }}
                                     >
                                       <p className="text-xs font-bold text-slate-800 truncate leading-tight">{s.clase.materia.nombre}</p>
                                       <p className="text-[11px] text-slate-500 truncate mt-0.5">{s.clase.docente}</p>
                                       <p className="text-[10px] text-slate-400 font-mono mt-1.5 bg-white inline-block px-1.5 py-0.5 rounded border border-slate-200">
                                         {s.sesion.horaInicio.substring(0,5)} - {s.sesion.horaFin.substring(0,5)}
                                       </p>
                                     </div>
                                   ))}
                                 </div>
                                 <div className="p-3 border-t border-slate-100 bg-slate-50 rounded-b-xl">
                                   <button 
                                      onClick={() => {
                                        const sH = Math.floor(group.start + 6).toString().padStart(2,'0');
                                        const sM = Math.round((group.start - Math.floor(group.start)) * 60).toString().padStart(2,'0');
                                        onCellClick(day, `${sH}:${sM}`);
                                        setActivePopover(null);
                                      }}
                                      className="w-full flex items-center justify-center gap-1.5 py-2.5 bg-white border-2 border-teal-500 rounded-xl text-teal-600 font-bold text-xs hover:bg-teal-50 transition-colors shadow-sm"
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
             </div>"""

content = content.replace(old_overlay, new_overlay)

# Add click listener to main wrapping element to close popover when clicking outside
content = content.replace("<main className=\"flex-1 bg-slate-50 overflow-hidden flex flex-col relative z-0\">", 
                          "<main className=\"flex-1 bg-slate-50 overflow-hidden flex flex-col relative z-0\" onClick={() => setActivePopover(null)}>")

with open(file_path, "w") as f:
    f.write(content)

print("MainGrid.jsx patched.")
