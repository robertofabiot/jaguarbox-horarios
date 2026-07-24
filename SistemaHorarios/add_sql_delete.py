import os
import re

entity_dir = "/home/ro/Projects/ProyectoHorarios-ConexionSegundoIntento/SistemaHorarios/src/main/java/org/uam/sistemahorarios/entity"

for filename in os.listdir(entity_dir):
    if filename.endswith(".java") and filename != "EntidadBase.java" and filename != "RolUsuario.java":
        filepath = os.path.join(entity_dir, filename)
        with open(filepath, "r") as f:
            content = f.read()
        
        # Check if @Table exists
        table_match = re.search(r'@Table\(name\s*=\s*"([^"]+)"\)', content)
        if table_match:
            table_name = table_match.group(1)
            
            # Check if @SQLDelete is already there
            if "@SQLDelete" not in content:
                # Add import if missing
                if "import org.hibernate.annotations.SQLDelete;" not in content:
                    content = content.replace("import jakarta.persistence.Table;", "import jakarta.persistence.Table;\nimport org.hibernate.annotations.SQLDelete;")
                
                # Add annotation before public class
                sql_delete = f'@SQLDelete(sql = "UPDATE {table_name} SET activo = false WHERE id = ?")'
                content = re.sub(r'(public class [A-Z])', f'{sql_delete}\n\\1', content)
                
                with open(filepath, "w") as f:
                    f.write(content)
                print(f"Updated {filename} with table {table_name}")
