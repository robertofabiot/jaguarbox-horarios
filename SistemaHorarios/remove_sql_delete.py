import os
import re

entity_dir = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/SistemaHorarios/src/main/java/org/uam/sistemahorarios/entity"

for filename in os.listdir(entity_dir):
    if filename.endswith(".java"):
        filepath = os.path.join(entity_dir, filename)
        with open(filepath, "r") as f:
            content = f.read()
        
        new_content = content.replace("import org.hibernate.annotations.SQLDelete;\n", "")
        new_content = re.sub(r'@SQLDelete\(sql = "[^"]+"\)\n', '', new_content)
        
        if content != new_content:
            with open(filepath, "w") as f:
                f.write(new_content)
            print(f"Removed SQLDelete from {filename}")
