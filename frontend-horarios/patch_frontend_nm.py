import json

app_path = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/App.jsx"
modal_path = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/components/ModalNuevaClase.jsx"

with open(app_path, "r") as f:
    app_content = f.read()

# 1. Update fetchClases mapping
app_old1 = "docenteObj: c.docente"
app_new1 = "docenteObj: c.docente,\n          carrerasIds: c.carreras ? c.carreras.map(cr => cr.id) : []"
app_content = app_content.replace(app_old1, app_new1)

# 2. Pass carreras to ModalNuevaClase
app_old2 = "          carreraId={selectedCarreraId}"
app_new2 = "          carreraId={selectedCarreraId}\n          carreras={carreras}"
app_content = app_content.replace(app_old2, app_new2)

with open(app_path, "w") as f:
    f.write(app_content)
print("App.jsx updated")

with open(modal_path, "r") as f:
    modal_content = f.read()

# 1. Update props
modal_old1 = "export default function ModalNuevaClase({ isOpen, onClose, initialData, claseSeleccionada, materias, versionId, carreraId, onSave }) {"
modal_new1 = "export default function ModalNuevaClase({ isOpen, onClose, initialData, claseSeleccionada, materias, versionId, carreraId, carreras, onSave }) {"
modal_content = modal_content.replace(modal_old1, modal_new1)

# 2. Add states
modal_old2 = "  const [loadingCatalogos, setLoadingCatalogos] = useState(true);"
modal_new2 = """  const [loadingCatalogos, setLoadingCatalogos] = useState(true);
  
  const [esCompartida, setEsCompartida] = useState(false);
  const [carrerasAdicionales, setCarrerasAdicionales] = useState([]);"""
modal_content = modal_content.replace(modal_old2, modal_new2)

# 3. Initialize states
modal_old3 = """        setFormData({
          materiaId: claseSeleccionada.materia?.id || '',
          docenteId: claseSeleccionada.docenteObj?.id || '',
          grupo: claseSeleccionada.grupo || 1,
          modalidad: claseSeleccionada.modalidad || 'Presencial',
          fija: claseSeleccionada.fija || false,
          dia: claseSeleccionada.sesiones?.[0]?.dia || 'Lunes',
          horaInicio: claseSeleccionada.sesiones?.[0]?.horaInicio || '08:00',
          horaFin: claseSeleccionada.sesiones?.[0]?.horaFin || '10:00'
        });"""
modal_new3 = """        setFormData({
          materiaId: claseSeleccionada.materia?.id || '',
          docenteId: claseSeleccionada.docenteObj?.id || '',
          grupo: claseSeleccionada.grupo || 1,
          modalidad: claseSeleccionada.modalidad || 'Presencial',
          fija: claseSeleccionada.fija || false,
          dia: claseSeleccionada.sesiones?.[0]?.dia || 'Lunes',
          horaInicio: claseSeleccionada.sesiones?.[0]?.horaInicio || '08:00',
          horaFin: claseSeleccionada.sesiones?.[0]?.horaFin || '10:00'
        });
        const cIds = claseSeleccionada.carrerasIds || [];
        const adicionales = cIds.filter(id => id !== carreraId);
        setEsCompartida(adicionales.length > 0);
        setCarrerasAdicionales(adicionales);"""
modal_content = modal_content.replace(modal_old3, modal_new3)

modal_old4 = """        setFormData({
          materiaId: initialData.materia?.id || '',
          docenteId: '',
          grupo: 1,
          modalidad: 'Presencial',
          fija: false,
          dia: day,
          horaInicio: hour,
          horaFin: `${endH}:${endM}`
        });"""
modal_new4 = """        setFormData({
          materiaId: initialData.materia?.id || '',
          docenteId: '',
          grupo: 1,
          modalidad: 'Presencial',
          fija: false,
          dia: day,
          horaInicio: hour,
          horaFin: `${endH}:${endM}`
        });
        setEsCompartida(false);
        setCarrerasAdicionales([]);"""
modal_content = modal_content.replace(modal_old4, modal_new4)

modal_old5 = """        setFormData({
          materiaId: '',
          docenteId: '',
          grupo: 1,
          modalidad: 'Presencial',
          fija: false,
          dia: 'Lunes',
          horaInicio: '08:00',
          horaFin: '10:00'
        });"""
modal_new5 = """        setFormData({
          materiaId: '',
          docenteId: '',
          grupo: 1,
          modalidad: 'Presencial',
          fija: false,
          dia: 'Lunes',
          horaInicio: '08:00',
          horaFin: '10:00'
        });
        setEsCompartida(false);
        setCarrerasAdicionales([]);"""
modal_content = modal_content.replace(modal_old5, modal_new5)

# 4. Generate Payload
modal_old6 = """    const payload = {
      horarioVersionId: versionId,
      carreraId: carreraId,
      materiaId: formData.materiaId,"""
modal_new6 = """    const allCarreras = [carreraId];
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
      materiaId: formData.materiaId,"""
modal_content = modal_content.replace(modal_old6, modal_new6)

# 5. UI elements
modal_old7 = """               <AlertCircle className="w-5 h-5 text-slate-400 shrink-0 ml-2" />
             </label>
            </div>
          </div>
         )}"""
modal_new7 = """               <AlertCircle className="w-5 h-5 text-slate-400 shrink-0 ml-2" />
             </label>
            </div>
            
            <div className="pt-4 pb-2 border-t border-slate-100 mt-4">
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
            </div>

          </div>
         )}"""
modal_content = modal_content.replace(modal_old7, modal_new7)

with open(modal_path, "w") as f:
    f.write(modal_content)
print("ModalNuevaClase.jsx updated")
