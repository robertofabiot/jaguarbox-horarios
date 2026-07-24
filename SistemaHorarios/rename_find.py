import os

src_dir = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/SistemaHorarios/src/main/java/org/uam/sistemahorarios"

for root, _, files in os.walk(src_dir):
    for file in files:
        if file.endswith(".java"):
            filepath = os.path.join(root, file)
            with open(filepath, "r") as f:
                content = f.read()
            
            new_content = content.replace("findByActivoTrueOrderBy", "findAllByOrderBy")
            
            if new_content != content:
                with open(filepath, "w") as f:
                    f.write(new_content)
                print(f"Updated {file}")
