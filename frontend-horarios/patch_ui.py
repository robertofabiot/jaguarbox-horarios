import re

file_path = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/components/ModalNuevaClase.jsx"

with open(file_path, "r") as f:
    content = f.read()

# 1. Update imports
import_old = "import { X, Plus, Clock, Calendar, Check, AlertCircle } from 'lucide-react';"
import_new = "import { X, Plus, Clock, Calendar, Check, AlertCircle, ChevronDown, Trash2 } from 'lucide-react';"
content = content.replace(import_old, import_new)

# 2. Add current carrera helpers
helpers_insert = """
  const currentCarrera = (carreras || []).find(c => c.id === carreraId);
  const currAno = currentCarrera ? Math.ceil(currentCarrera.semestre / 2) : 1;
  const currSem = currentCarrera ? currentCarrera.semestre : 1;

"""
# insert before the return statement
content = content.replace("  return (\n    <div className=\"fixed", helpers_insert + "  return (\n    <div className=\"fixed")

# 3. Replace "Clase compartida" section
section_old = """            <div className="pt-4 pb-2 border-t border-slate-100 mt-4">
              <label className="flex items-center space-x-3 cursor-pointer">
                <div className="relative">
                  <input type="checkbox" className="sr-only" checked={esCompartida} onChange={e => setEsCompartida(e.target.checked)} />
                  <div className={`block w-10 h-6 rounded-full transition-colors ${esCompartida ? 'bg-teal-500' : 'bg-slate-300'}`}></div>
                  <div className={`dot absolute left-1 top-1 bg-white w-4 h-4 rounded-full transition-transform ${esCompartida ? 'transform translate-x-4' : ''}`}></div>
                </div>
                <span className="text-sm font-bold text-slate-800">Clase compartida (Aparece en otras carreras)</span>
              </label>
              
              {esCompartida && (
                <div className="mt-4 space-y-3">
                  {carrerasAdicionales.map((cId, index) => (
                    <div key={index} className="flex items-center gap-3">
                      <select
                        value={cId}
                        onChange={(e) => {
                          const newArr = [...carrerasAdicionales];
                          newArr[index] = e.target.value;
                          setCarrerasAdicionales(newArr);
                        }}
                        className="flex-1 bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 text-sm font-medium focus:outline-none focus:ring-2 focus:ring-teal-500 focus:border-teal-500"
                      >
                        <option value="">Seleccione carrera adicional...</option>
                        {(carreras || []).filter(c => c.id !== carreraId).map(c => (
                          <option key={c.id} value={c.id}>{c.nombre} - {c.semestre} Semestre</option>
                        ))}
                      </select>
                      <button
                        type="button"
                        onClick={() => setCarrerasAdicionales(carrerasAdicionales.filter((_, i) => i !== index))}
                        className="text-red-500 hover:text-red-700 hover:bg-red-50 p-1.5 rounded-lg transition-colors"
                      >
                        <X className="w-4 h-4" />
                      </button>
                    </div>
                  ))}
                  <button
                    type="button"
                    onClick={() => setCarrerasAdicionales([...carrerasAdicionales, ''])}
                    className="text-teal-600 hover:bg-teal-50 px-3 py-1.5 rounded-lg text-sm font-medium flex items-center transition-colors"
                  >
                    <Plus className="w-4 h-4 mr-1" /> Añadir otra carrera
                  </button>
                </div>
              )}
            </div>"""

section_new = """            <div className="pt-6 border-t border-slate-100 mt-6">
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
                        <span className="px-2.5 py-0.5 rounded-full bg-teal-100 text-teal-800 text-[10px] font-bold uppercase tracking-wider">{currAno}° año</span>
                        <span className="px-2.5 py-0.5 rounded-full bg-slate-800 text-slate-100 text-[10px] font-bold uppercase tracking-wider">{currSem}er sem</span>
                      </div>
                    </div>
                  </div>

                  {/* Filas Adicionales */}
                  {carrerasAdicionales.map((cId, index) => {
                    const selC = (carreras || []).find(c => c.id === cId);
                    const ano = selC ? Math.ceil(selC.semestre / 2) : 1;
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
                                  <span className="px-2 py-0.5 rounded-full bg-teal-100 text-teal-800 text-[10px] font-bold uppercase tracking-wider">{ano}° año</span>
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
            </div>"""
content = content.replace(section_old, section_new)

# 4. Replace Footer
footer_old = """        {/* Footer */}
        <div className="px-6 py-4 border-t border-slate-100 bg-slate-50 flex justify-end space-x-3">
          <button 
            onClick={onClose}
            className="px-5 py-2.5 text-sm font-bold text-slate-600 hover:text-slate-900 hover:bg-slate-200/50 rounded-xl transition-colors"
          >
            Cancelar
          </button>
          <button 
            onClick={() => handleSave(false)}
            className="px-6 py-2.5 text-sm font-bold text-white bg-teal-600 hover:bg-teal-700 shadow-md hover:shadow-lg rounded-xl transition-all transform hover:-translate-y-px flex items-center"
          >
            <Check className="w-4 h-4 mr-2" />
            Guardar clase
          </button>
        </div>"""

footer_new = """        {/* Footer */}
        <div className="px-6 py-5 border-t border-slate-100 bg-white flex justify-between items-center rounded-b-2xl">
          <div className="flex gap-3">
            <button 
              onClick={() => handleSave(false)}
              className="px-8 py-3 text-sm font-bold text-white bg-teal-500 hover:bg-teal-600 shadow-sm hover:shadow-md rounded-xl transition-all"
            >
              Guardar clase
            </button>
            <button 
              onClick={onClose}
              className="px-8 py-3 text-sm font-bold text-teal-600 border-2 border-teal-500 hover:bg-teal-50 rounded-xl transition-colors"
            >
              Cancelar
            </button>
          </div>
          <button 
            className="p-2.5 rounded-xl border-2 border-rose-200 text-rose-400 hover:bg-rose-50 hover:border-rose-300 hover:text-rose-500 transition-colors"
            title="Eliminar clase"
          >
            <Trash2 className="w-5 h-5" />
          </button>
        </div>"""
content = content.replace(footer_old, footer_new)

with open(file_path, "w") as f:
    f.write(content)
print("Patch applied.")
