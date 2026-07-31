import React, { useState, useEffect } from 'react';
import { X, Plus, Clock, Calendar, Check, AlertCircle, ChevronDown, Trash2 } from 'lucide-react';
import ModalConfirmacionGuardar from './ModalConfirmacionGuardar';

export default function ModalNuevaClase({ isOpen, onClose, initialData, claseSeleccionada, materias, versionId, currentVersion, carreraId, carreras, onSave, onDelete, onVersionCloned }) {
  const [formData, setFormData] = useState({
    materiaId: '',
    docenteId: '',
    grupo: 1,
    modalidad: 'Presencial',
    fija: false,
    sesiones: [{ dia: 'Lunes', horaInicio: '08:00', horaFin: '10:00' }]
  });

  const [docentes, setDocentes] = useState([]);
  const [grupos, setGrupos] = useState([]);
  const [loadingCatalogos, setLoadingCatalogos] = useState(true);
  
  const [esCompartida, setEsCompartida] = useState(false);
  const [carrerasAdicionales, setCarrerasAdicionales] = useState([]);
  
  const [errores, setErrores] = useState([]);
  const [advertencias, setAdvertencias] = useState([]);
  const [esperandoConfirmacion, setEsperandoConfirmacion] = useState(false);

  useEffect(() => {
    if (isOpen) {
      setLoadingCatalogos(true);
      Promise.all([
        fetch('http://localhost:8080/api/docentes/activos').then(res => res.json()).catch(() => []),
        fetch('http://localhost:8080/api/grupos').then(res => res.json()).catch(() => [])
      ])
      .then(([docentesData, gruposData]) => {
        setDocentes(docentesData || []);
        setGrupos(gruposData || []);
      })
      .finally(() => {
        setLoadingCatalogos(false);
      });
    }
  }, [isOpen]);

  const [initialState, setInitialState] = useState(null);
  const [showConfirm, setShowConfirm] = useState(false);

  useEffect(() => {
    if (isOpen) {
      let newForm = null;
      let newEsCompartida = false;
      let newCarrerasAdicionales = [];

      if (claseSeleccionada) {
        newForm = {
          materiaId: claseSeleccionada.materia?.id || '',
          docenteId: claseSeleccionada.docenteObj?.id || '',
          grupo: claseSeleccionada.grupo || 1,
          modalidad: claseSeleccionada.modalidad || 'Presencial',
          fija: claseSeleccionada.fija || false,
          sesiones: claseSeleccionada.sesiones?.length > 0 
            ? claseSeleccionada.sesiones.map(s => ({ dia: s.dia, horaInicio: s.horaInicio, horaFin: s.horaFin }))
            : [{ dia: 'Lunes', horaInicio: '08:00', horaFin: '10:00' }]
        };
        const cIds = claseSeleccionada.carrerasIds || [];
        const adicionales = cIds.filter(id => id !== carreraId);
        newEsCompartida = adicionales.length > 0;
        newCarrerasAdicionales = adicionales;
      } else if (initialData) {
        let day = 'Lunes';
        let hour = '08:00';
        
        if (initialData.initialCell) {
          const parts = initialData.initialCell.split('-');
          if (parts.length === 2) {
            day = parts[0];
            hour = parts[1];
          }
        }

        const [h, m] = hour.split(':').map(Number);
        const endH = Math.min(22, h + 2).toString().padStart(2, '0');
        const endM = m.toString().padStart(2, '0');

        newForm = {
          materiaId: initialData.materia?.id || '',
          docenteId: '',
          grupo: 1,
          modalidad: 'Presencial',
          fija: false,
          sesiones: [{ dia: day, horaInicio: hour, horaFin: `${endH}:${endM}` }]
        };
      } else {
        newForm = {
          materiaId: '',
          docenteId: '',
          grupo: 1,
          modalidad: 'Presencial',
          fija: false,
          sesiones: [{ dia: 'Lunes', horaInicio: '08:00', horaFin: '10:00' }]
        };
      }

      setFormData(newForm);
      setEsCompartida(newEsCompartida);
      setCarrerasAdicionales(newCarrerasAdicionales);
      setInitialState({ form: newForm, compartida: newEsCompartida, adicionales: newCarrerasAdicionales });
    }
  }, [initialData, claseSeleccionada, isOpen, carreraId]);

  if (!isOpen) return null;

  const handleAddSession = () => {
    setFormData({
      ...formData,
      sesiones: [...formData.sesiones, { dia: 'Lunes', horaInicio: '08:00', horaFin: '10:00' }]
    });
  };

  const handleClose = () => {
    const currentState = { form: formData, compartida: esCompartida, adicionales: carrerasAdicionales };
    const isDirty = initialState && JSON.stringify(currentState) !== JSON.stringify(initialState);
    if (isDirty) {
      setShowConfirm(true);
    } else {
      onClose();
    }
  };

  const handleSave = async (forzarGuardado = false) => {
    const selectedMateria = (materias || []).find(m => m.id === formData.materiaId);
    if (!selectedMateria) return alert("Por favor, selecciona una materia.");
    if (!versionId) return alert("No hay una versión de horario activa.");
    if (!carreraId) return alert("No hay carrera seleccionada.");

    const allCarreras = [carreraId];
    if (esCompartida) {
      carrerasAdicionales.forEach(cId => {
        if (cId && !allCarreras.includes(cId)) {
          allCarreras.push(cId);
        }
      });
    }

    const payload = {
      horarioVersionId: versionId,
      carreraIds: allCarreras,
      materiaId: formData.materiaId,
      docenteId: formData.docenteId,
      numeroGrupo: Number(formData.grupo) || 1,
      modalidadAsignada: formData.modalidad.toUpperCase().replace('Í', 'I'),
      bloqueada: formData.fija,
      sesiones: formData.sesiones.map(s => ({
        diaSemana: s.dia.toUpperCase().replace('É', 'E').replace('Á', 'A'),
        horaInicio: s.horaInicio,
        horaFin: s.horaFin
      }))
    };

    try {
      if (!forzarGuardado) {
        setErrores([]);
        setAdvertencias([]);
        
        const urlValidar = claseSeleccionada 
          ? `http://localhost:8080/api/clases-programadas/${claseSeleccionada.id}/validar`
          : 'http://localhost:8080/api/clases-programadas/validar';
        const methodValidar = claseSeleccionada ? 'PUT' : 'POST';

        const resValidar = await fetch(urlValidar, {
          method: methodValidar,
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(payload)
        });

        if (resValidar.ok) {
          const resultado = await resValidar.json();
          if (!resultado.valido) {
            setErrores(resultado.mensajes.filter(m => m.severidad === 'ERROR'));
            setEsperandoConfirmacion(false);
            return;
          } else if (resultado.mensajes && resultado.mensajes.length > 0) {
            setAdvertencias(resultado.mensajes.filter(m => m.severidad === 'ADVERTENCIA'));
            setEsperandoConfirmacion(true);
            return; 
          }
        } else {
          const errorData = await resValidar.json().catch(()=>null);
          if (errorData && errorData.mensajes) {
            setErrores(errorData.mensajes.filter(m => m.severidad === 'ERROR'));
            return;
          } else if (errorData && errorData.detalles) {
            setErrores(errorData.detalles.map(d => ({ mensaje: d })));
            return;
          }
          return alert("Error al validar: " + resValidar.status + (errorData ? JSON.stringify(errorData) : ''));
        }
      }

      let targetClassId = claseSeleccionada ? claseSeleccionada.id : null;
      let targetVersionId = versionId;

      if (claseSeleccionada && claseSeleccionada.estado === 'APROBADO') {
         if (!window.confirm("Esta clase está aprobada. Se creará una nueva versión del horario automáticamente para guardar esta modificación.\n\n¿Desea continuar?")) {
             return;
         }
         
         const obs = `Duplicada desde versión ${currentVersion?.numeroVersion || ''}. Creado para modificar clase ${selectedMateria.nombre}.`;
         const resClone = await fetch(`http://localhost:8080/api/horario-versiones/${versionId}/duplicar?observaciones=${encodeURIComponent(obs)}`, { method: 'POST' });
         if (!resClone.ok) return alert("Error al crear nueva versión.");
         const nuevaVersion = await resClone.json();
         
         targetVersionId = nuevaVersion.id;
         payload.horarioVersionId = targetVersionId;
         
         const resClases = await fetch(`http://localhost:8080/api/clases-programadas?horarioVersionId=${targetVersionId}&carreraId=${carreraId}`);
         const clasesNuevas = await resClases.json();
         const clonedClass = clasesNuevas.find(c => c.materia.id === formData.materiaId && c.numeroGrupo === formData.grupo);
         
         if (clonedClass) {
             targetClassId = clonedClass.id;
         } else {
             return alert("Error al encontrar la clase en la nueva versión.");
         }
      }

      const urlGuardar = targetClassId 
        ? `http://localhost:8080/api/clases-programadas/${targetClassId}`
        : 'http://localhost:8080/api/clases-programadas';
      const methodGuardar = targetClassId ? 'PUT' : 'POST';

      const resGuardar = await fetch(urlGuardar, {
        method: methodGuardar,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });

      if (resGuardar.ok) {
        setErrores([]);
        setAdvertencias([]);
        setEsperandoConfirmacion(false);
        
        if (targetVersionId !== versionId && onVersionCloned) {
            onVersionCloned(targetVersionId);
        }
        
        onSave(targetVersionId);
      } else {
        const errorData = await resGuardar.json().catch(()=>null);
        if (errorData && errorData.detalles) {
          alert("Error al guardar:\n" + errorData.detalles.join("\n"));
        } else {
          alert("Error al guardar: " + resGuardar.status + (errorData ? JSON.stringify(errorData) : ''));
        }
      }
    } catch (error) {
      console.error(error);
      alert("Error de red");
    }
  };


  const currentCarrera = (carreras || []).find(c => c.id === carreraId);
  const currSem = currentCarrera ? currentCarrera.semestre : 1;

  return (
    <>
    <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-6">
      {/* Backdrop */}
      <div 
        className="absolute inset-0 bg-slate-900/40 backdrop-blur-sm transition-opacity"
        onClick={handleClose}
      ></div>
      
      {/* Modal Window */}
      <div className="relative bg-white rounded-2xl shadow-2xl w-full max-w-xl overflow-hidden flex flex-col max-h-[90vh] animate-in fade-in zoom-in-95 duration-200">
        
        {/* Header */}
        <div className="px-6 py-4 flex justify-between items-center bg-white border-b border-slate-100">
          <div>
            <h2 className="text-xl font-bold text-slate-800">
              {claseSeleccionada ? 'Editar Clase' : 'Nueva Clase'}
            </h2>
            <p className="text-xs text-slate-500 mt-1">Configura los detalles de la asignación académica</p>
          </div>
          <button onClick={handleClose} className="text-slate-400 hover:text-slate-600 hover:bg-slate-100 p-2 rounded-full transition-colors focus:outline-none focus:ring-2 focus:ring-slate-200">
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Body */}
        {loadingCatalogos ? (
          <div className="p-12 text-center text-slate-500 font-medium flex-1 flex flex-col justify-center items-center">
            <div className="w-8 h-8 border-4 border-teal-200 border-t-teal-600 rounded-full animate-spin mb-4"></div>
            Cargando catálogos...
          </div>
        ) : (
          <div className="p-6 overflow-y-auto flex-1 space-y-6">
            
            <div className="grid grid-cols-2 gap-5">
              <div className="col-span-2">
                <label className="block text-sm font-semibold text-slate-700 mb-1.5">Materia</label>
                <select 
                  value={formData.materiaId}
                  onChange={e => setFormData({...formData, materiaId: e.target.value})}
                  className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-3 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                >
                  <option value="" disabled>Seleccione una materia...</option>
                {(materias || []).map(m => (
                  <option key={m.id} value={m.id}>{m.codigo} - {m.nombre}</option>
                ))}
              </select>
              </div>

              <div className="col-span-2 sm:col-span-1">
                <label className="block text-sm font-semibold text-slate-700 mb-1.5">Docente</label>
                <select 
                  value={formData.docenteId}
                  onChange={e => setFormData({...formData, docenteId: e.target.value})}
                  className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-3 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                >
                  <option value="">Seleccione docente...</option>
                {(docentes || []).map(d => (
                  <option key={d.id} value={d.id}>{d.nombres} {d.apellidos}</option>
                ))}
              </select>
              </div>

              <div className="col-span-2 sm:col-span-1">
                <label className="block text-sm font-semibold text-slate-700 mb-1.5 flex items-center">
                  Grupo (Código)
                </label>
                <input 
                  type="number"
                  min="1"
                  value={formData.grupo}
                  onChange={e => setFormData({...formData, grupo: parseInt(e.target.value) || 1})}
                  className="w-full bg-slate-50 border border-slate-200 rounded-xl px-4 py-3 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500 focus:bg-white transition-all hover:border-slate-300"
                />
              </div>

            <div className="col-span-2">
              <label className="block text-sm font-semibold text-slate-700 mb-1.5">Modalidad</label>
              <div className="grid grid-cols-3 gap-3">
                {['Presencial', 'Virtual', 'Híbrida'].map(mod => (
                  <button
                    key={mod}
                    type="button"
                    onClick={() => setFormData({...formData, modalidad: mod})}
                    className={`py-2 px-3 text-sm font-medium rounded-lg border transition-all flex justify-center items-center ${formData.modalidad === mod ? 'bg-teal-50 border-teal-500 text-teal-700 shadow-sm' : 'bg-white border-slate-200 text-slate-600 hover:border-slate-300 hover:bg-slate-50'}`}
                  >
                    {formData.modalidad === mod && <Check className="w-3.5 h-3.5 mr-1.5" />}
                    {mod}
                  </button>
                ))}
              </div>
            </div>
          </div>

          <div className="pt-5 border-t border-slate-100">
            <h3 className="text-sm font-bold text-slate-800 mb-3 flex items-center">
              <Calendar className="w-4 h-4 mr-2 text-teal-600" />
              Horario de Sesiones
            </h3>
            
            {formData.sesiones.map((sesion, index) => (
              <div key={index} className="bg-white border border-slate-200 rounded-xl p-4 mb-3 shadow-sm hover:border-teal-200 transition-colors relative group">
                {formData.sesiones.length > 1 && (
                  <button 
                    onClick={() => {
                      const newSesiones = [...formData.sesiones];
                      newSesiones.splice(index, 1);
                      setFormData({...formData, sesiones: newSesiones});
                    }}
                    className="absolute -top-2 -right-2 bg-red-100 text-red-600 rounded-full p-1 opacity-0 group-hover:opacity-100 transition-opacity hover:bg-red-200 shadow-sm"
                  >
                    <X className="w-4 h-4" />
                  </button>
                )}
                <div className="flex flex-wrap sm:flex-nowrap items-center gap-3">
                  <select 
                    value={sesion.dia}
                    onChange={e => {
                      const newSesiones = [...formData.sesiones];
                      newSesiones[index].dia = e.target.value;
                      setFormData({...formData, sesiones: newSesiones});
                    }}
                    className="flex-1 min-w-[120px] bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 text-sm font-medium focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500"
                  >
                    {['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'].map(d => (
                      <option key={d} value={d}>{d}</option>
                    ))}
                  </select>
                  
                  <div className="flex items-center gap-2 bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 focus-within:ring-2 focus-within:ring-teal-500 focus-within:border-teal-500">
                    <Clock className="w-4 h-4 text-slate-400 shrink-0" />
                    <input 
                      type="time" 
                      value={sesion.horaInicio}
                      onChange={e => {
                        const newSesiones = [...formData.sesiones];
                        newSesiones[index].horaInicio = e.target.value;
                        setFormData({...formData, sesiones: newSesiones});
                      }}
                      className="bg-transparent text-sm font-medium focus:outline-none w-full"
                    />
                  </div>
                  
                  <span className="text-slate-400 font-medium hidden sm:inline">-</span>
                  
                  <div className="flex items-center gap-2 bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 focus-within:ring-2 focus-within:ring-teal-500 focus-within:border-teal-500">
                    <Clock className="w-4 h-4 text-slate-400 shrink-0" />
                    <input 
                      type="time" 
                      value={sesion.horaFin}
                      onChange={e => {
                        const newSesiones = [...formData.sesiones];
                        newSesiones[index].horaFin = e.target.value;
                        setFormData({...formData, sesiones: newSesiones});
                      }}
                      className="bg-transparent text-sm font-medium focus:outline-none w-full"
                    />
                  </div>
                </div>
              </div>
            ))}

            <button 
              onClick={handleAddSession}
              className="w-full py-2.5 border border-dashed border-slate-300 rounded-xl text-teal-600 hover:bg-teal-50 hover:border-teal-300 flex items-center justify-center text-sm font-semibold transition-all shadow-sm"
            >
              <Plus className="w-4 h-4 mr-2" />
              Añadir otra sesión / repetición
            </button>
          </div>

          <div className="pt-4 pb-2">
             <label className="flex items-start space-x-3 cursor-pointer group bg-slate-50/50 p-4 rounded-xl border border-slate-100 hover:border-slate-200 transition-colors">
               <div className="relative flex items-center justify-center mt-0.5">
                 <input 
                   type="checkbox" 
                   checked={formData.fija}
                   onChange={e => setFormData({...formData, fija: e.target.checked})}
                   className="peer appearance-none w-5 h-5 border-2 border-slate-300 rounded bg-white checked:bg-slate-700 checked:border-slate-700 transition-colors cursor-pointer focus:ring-2 focus:ring-slate-400 focus:ring-offset-1" 
                 />
                 <Check className="absolute w-3.5 h-3.5 text-white opacity-0 peer-checked:opacity-100 pointer-events-none transition-opacity" strokeWidth={3} />
               </div>
               <div className="flex-1">
                 <span className="text-sm font-bold text-slate-800 group-hover:text-slate-900 transition-colors">Clase fija (compartida)</span>
                 <p className="text-xs text-slate-500 mt-1 leading-relaxed">
                   Marcar si la clase tiene inamovilidad logística (ej. laboratorios de facultad o clases transversales). Se mostrará en gris oscuro.
                 </p>
               </div>
               <AlertCircle className="w-5 h-5 text-slate-400 shrink-0 ml-2" />
             </label>
            </div>
            
            <div className="pt-6 border-t border-slate-100 mt-6">
              <div className="flex justify-between items-start mb-4">
                <div>
                  <h3 className="text-sm font-bold text-slate-800">Clase compartida</h3>
                  <p className="text-xs text-slate-500 mt-0.5">Aparece en otras carreras</p>
                </div>
                <label className="relative flex items-center cursor-pointer mt-1">
                  <input type="checkbox" className="sr-only" checked={esCompartida} onChange={e => setEsCompartida(e.target.checked)} />
                  <div className={`block w-11 h-6 rounded-full transition-colors duration-300 ease-in-out ${esCompartida ? 'bg-teal-500' : 'bg-slate-300'}`}></div>
                  <div className={`dot absolute left-1 top-1 bg-white w-4 h-4 rounded-full transition-transform duration-300 ease-in-out ${esCompartida ? 'transform translate-x-5' : ''}`}></div>
                </label>
              </div>

              {esCompartida && (
                <div className="bg-slate-50/80 rounded-2xl border-l-[6px] border-l-teal-700 p-5 shadow-sm">
                  {/* Fila 1 (Fija) */}
                  <div className="mb-4">
                    <label className="block text-[11px] font-bold text-slate-600 mb-1.5 uppercase tracking-wide">CARRERA 1</label>
                    <div className="flex items-center w-full bg-[#e8eef2] border border-transparent rounded-xl px-4 py-3">
                      <span className="text-sm font-medium text-slate-700 flex-1 truncate">
                        {currentCarrera ? currentCarrera.nombre : 'Cargando...'}
                      </span>
                      <div className="flex items-center gap-2 ml-3 shrink-0">
                        <span className="px-2.5 py-0.5 rounded-full bg-slate-800 text-slate-100 text-[10px] font-bold uppercase tracking-wider">{currSem}er sem</span>
                      </div>
                    </div>
                  </div>

                  {/* Filas Adicionales */}
                  {carrerasAdicionales.map((cId, index) => {
                    const selC = (carreras || []).find(c => c.id === cId);
                    const sem = selC ? selC.semestre : 1;

                    return (
                      <div key={index} className="mb-3 relative group">
                        <label className="block text-[11px] font-bold text-slate-600 mb-1.5 uppercase tracking-wide">CARRERA {index + 2}</label>
                        <div className="flex items-center gap-3">
                          <div className="relative flex-1">
                            <select
                              value={cId}
                              onChange={(e) => {
                                const newArr = [...carrerasAdicionales];
                                newArr[index] = e.target.value;
                                setCarrerasAdicionales(newArr);
                              }}
                              className="w-full bg-white border border-slate-200 rounded-xl pl-4 pr-32 py-3 text-sm font-medium text-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-500 appearance-none shadow-sm"
                            >
                              <option value="" disabled>Seleccionar carrera...</option>
                              {(carreras || []).filter(c => c.id !== carreraId).map(c => (
                                <option key={c.id} value={c.id}>{c.nombre}</option>
                              ))}
                            </select>
                            <div className="absolute inset-y-0 right-0 flex items-center pr-3 pointer-events-none">
                              {selC && (
                                <div className="flex items-center gap-1.5 mr-5">
                                  <span className="px-2 py-0.5 rounded-full bg-slate-800 text-slate-100 text-[10px] font-bold uppercase tracking-wider">{sem}er sem</span>
                                </div>
                              )}
                              <ChevronDown className="w-4 h-4 text-slate-400" />
                            </div>
                          </div>
                          <button
                            type="button"
                            onClick={() => setCarrerasAdicionales(carrerasAdicionales.filter((_, i) => i !== index))}
                            className="text-slate-400 hover:text-red-500 transition-colors p-2 shrink-0 bg-white border border-slate-200 rounded-xl shadow-sm hover:border-red-200 hover:bg-red-50"
                          >
                            <X className="w-5 h-5" />
                          </button>
                        </div>
                      </div>
                    );
                  })}
                  
                  <button
                    type="button"
                    onClick={() => setCarrerasAdicionales([...carrerasAdicionales, ''])}
                    className="text-teal-600 hover:bg-teal-50 px-3 py-2 rounded-xl text-sm font-bold flex items-center transition-colors mt-4 -ml-1"
                  >
                    <Plus className="w-4 h-4 mr-1.5 stroke-[3]" /> Añadir otra carrera
                  </button>
                </div>
              )}
            </div>

          </div>
         )}

        {(errores.length > 0 || advertencias.length > 0) && (
          <div className="px-6 py-4">
            {errores.length > 0 && (
              <div className="bg-red-50 text-red-700 p-4 rounded-xl border border-red-200 mb-3">
                <h4 className="font-bold flex items-center mb-2"><AlertCircle className="w-5 h-5 mr-2"/> No se puede guardar</h4>
                <ul className="list-disc pl-5 text-sm space-y-1">
                  {errores.map((e, i) => <li key={i}>{e.mensaje}</li>)}
                </ul>
              </div>
            )}
            {advertencias.length > 0 && (
              <div className="bg-amber-50 text-amber-700 p-4 rounded-xl border border-amber-200">
                <h4 className="font-bold flex items-center mb-2"><AlertCircle className="w-5 h-5 mr-2"/> Advertencias</h4>
                <ul className="list-disc pl-5 text-sm space-y-1 mb-3">
                  {advertencias.map((a, i) => <li key={i}>{a.mensaje}</li>)}
                </ul>
                {esperandoConfirmacion && (
                  <button onClick={() => handleSave(true)} className="bg-amber-600 hover:bg-amber-700 text-white font-bold py-1.5 px-4 rounded-lg text-sm transition-colors">
                    Ignorar y Guardar de todos modos
                  </button>
                )}
              </div>
            )}
          </div>
        )}

        {/* Footer */}
        <div className="px-6 py-5 border-t border-slate-100 bg-white flex justify-between items-center rounded-b-2xl">
          <div className="flex gap-3">
            <button 
              onClick={() => handleSave(false)}
              className="px-8 py-3 text-sm font-bold text-white bg-teal-500 hover:bg-teal-600 shadow-sm hover:shadow-md rounded-xl transition-all"
            >
              Guardar clase
            </button>
            <button 
              onClick={handleClose}
              className="px-8 py-3 text-sm font-bold text-teal-600 border-2 border-teal-500 hover:bg-teal-50 rounded-xl transition-colors"
            >
              Cancelar
            </button>
          </div>
          {claseSeleccionada && (
            <button 
              onClick={onDelete}
              className="p-2.5 rounded-xl border-2 border-rose-200 text-rose-400 hover:bg-rose-50 hover:border-rose-300 hover:text-rose-500 transition-colors"
              title="Eliminar clase"
            >
              <Trash2 className="w-5 h-5" />
            </button>
          )}
        </div>

      </div>
    </div>
    {showConfirm && (
      <ModalConfirmacionGuardar 
        onGuardar={() => { setShowConfirm(false); handleSave(false); }}
        onDescartar={() => { setShowConfirm(false); onClose(); }}
        onCancelar={() => setShowConfirm(false)}
      />
    )}
    </>
  );
}
