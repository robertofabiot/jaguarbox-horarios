import os
import re

app_path = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/App.jsx"
modal_path = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/components/ModalNuevaClase.jsx"

with open(app_path, "r") as f:
    app_content = f.read()

# 1. Add selectedCarreraId state
app_content = app_content.replace(
    "const [carreras, setCarreras] = useState([]);",
    "const [carreras, setCarreras] = useState([]);\n  const [selectedCarreraId, setSelectedCarreraId] = useState(null);"
)

# 2. Update fetchCarreras to select the first one
fetch_carreras_old = """        setCarreras(data);"""
fetch_carreras_new = """        setCarreras(data);
        if (data && data.length > 0) {
          setSelectedCarreraId(prev => prev || data[0].id);
        }"""
app_content = app_content.replace(fetch_carreras_old, fetch_carreras_new)

# 3. Update fetchClases signature and URL
app_content = app_content.replace(
    "const fetchClases = async (versionId) => {",
    "const fetchClases = async (versionId, carreraId) => {\n    if (!versionId || !carreraId) return setClasesProgramadas([]);"
)
app_content = app_content.replace(
    "const response = await fetch(`http://localhost:8080/api/clases-programadas${versionId ? `?horarioVersionId=${versionId}` : ''}`);",
    "const response = await fetch(`http://localhost:8080/api/clases-programadas?horarioVersionId=${versionId}&carreraId=${carreraId}`);"
)

# 4. Update useEffect for fetchClases
use_effect_old = """  React.useEffect(() => {
    if (currentVersion) {
      fetchClases(currentVersion.id);
    }
  }, [currentVersion]);"""
use_effect_new = """  React.useEffect(() => {
    if (currentVersion && selectedCarreraId) {
      fetchClases(currentVersion.id, selectedCarreraId);
    }
  }, [currentVersion, selectedCarreraId]);"""
app_content = app_content.replace(use_effect_old, use_effect_new)

# 5. Pass props to TopBar
topbar_old = """        <TopBar 
          currentVersion={currentVersion}
          onOpenVersiones={() => setIsPanelVersionesOpen(true)}
          onExportar={() => setIsModalExportacionOpen(true)}
        />"""
topbar_new = """        <TopBar 
          currentVersion={currentVersion}
          onOpenVersiones={() => setIsPanelVersionesOpen(true)}
          onExportar={() => setIsModalExportacionOpen(true)}
          carreras={carreras}
          selectedCarreraId={selectedCarreraId}
          onCarreraChange={setSelectedCarreraId}
        />"""
app_content = app_content.replace(topbar_old, topbar_new)

# 6. Pass carreraId to ModalNuevaClase
modal_old = """          versionId={currentVersion?.id}
          onSave={async () => {
            // Ya no usamos el onSave de App.jsx para la creación de clase porque la logica y API van adentro del Modal
            await fetchClases(currentVersion?.id);"""
modal_new = """          versionId={currentVersion?.id}
          carreraId={selectedCarreraId}
          onSave={async () => {
            await fetchClases(currentVersion?.id, selectedCarreraId);"""
app_content = app_content.replace(modal_old, modal_new)

with open(app_path, "w") as f:
    f.write(app_content)
print("App.jsx updated")

# Update ModalNuevaClase.jsx
with open(modal_path, "r") as f:
    modal_content = f.read()

# Add carreraId to props
modal_content = modal_content.replace(
    "export default function ModalNuevaClase({ isOpen, onClose, initialData, claseSeleccionada, materias, versionId, onSave }) {",
    "export default function ModalNuevaClase({ isOpen, onClose, initialData, claseSeleccionada, materias, versionId, carreraId, onSave }) {"
)

# Check for carreraId
modal_content = modal_content.replace(
    "if (!formData.docenteId) return alert(\"Por favor selecciona un docente.\");",
    "if (!formData.docenteId) return alert(\"Por favor selecciona un docente.\");\n    if (!carreraId) return alert(\"No hay carrera seleccionada.\");"
)

# Add carreraId to payload
payload_old = """      horarioVersionId: versionId,
      materiaId: formData.materiaId,"""
payload_new = """      horarioVersionId: versionId,
      carreraId: carreraId,
      materiaId: formData.materiaId,"""
modal_content = modal_content.replace(payload_old, payload_new)

with open(modal_path, "w") as f:
    f.write(modal_content)
print("ModalNuevaClase.jsx updated")
