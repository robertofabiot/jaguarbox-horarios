import os
import re

components_dir = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/frontend-horarios/src/components"

# Clean up ModalDocente.jsx
modal_docente_path = os.path.join(components_dir, "ModalDocente.jsx")
with open(modal_docente_path, "r") as f:
    content = f.read()
# Remove activo state
content = re.sub(r'\s*activo:\s*(true|false|initialData\.activo !== false),?\s*', '', content)
# Remove the toggle block
toggle_pattern = r'<div className="pt-4 pb-2 border-t border-slate-100">\s*<label.*?</label>\s*</div>'
content = re.sub(toggle_pattern, '', content, flags=re.DOTALL)
with open(modal_docente_path, "w") as f:
    f.write(content)

# Clean up ModalCarrera.jsx
modal_carrera_path = os.path.join(components_dir, "ModalCarrera.jsx")
with open(modal_carrera_path, "r") as f:
    content = f.read()
content = re.sub(r'\s*activo:\s*(true|false|initialData\.activo !== false),?\s*', '', content)
with open(modal_carrera_path, "w") as f:
    f.write(content)

# Clean up ModalMateria.jsx (if it has one)
modal_materia_path = os.path.join(components_dir, "ModalMateria.jsx")
with open(modal_materia_path, "r") as f:
    content = f.read()
content = re.sub(r'\s*activo:\s*(true|false|initialData\.activo !== false),?\s*', '', content)
toggle_pattern_materia = r'<div className="pt-4 pb-2 border-t border-slate-100">\s*<label.*?</label>\s*</div>'
content = re.sub(toggle_pattern_materia, '', content, flags=re.DOTALL)
with open(modal_materia_path, "w") as f:
    f.write(content)

# Clean up Sidebar.jsx
sidebar_path = os.path.join(components_dir, "Sidebar.jsx")
with open(sidebar_path, "r") as f:
    content = f.read()
# Remove the span for docente
content = re.sub(r'<span className=\{`flex h-2\.5 w-2\.5 rounded-full \$\{docente\.activo \? .*?></span>', '', content)
# Remove the span for carrera
content = re.sub(r'<span className=\{`flex h-2\.5 w-2\.5 rounded-full \$\{carrera\.activo \? .*?></span>', '', content)
with open(sidebar_path, "w") as f:
    f.write(content)
