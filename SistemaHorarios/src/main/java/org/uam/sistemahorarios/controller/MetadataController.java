package org.uam.sistemahorarios.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.enums.DiaSemana;
import org.uam.sistemahorarios.enums.EstadoCivil;
import org.uam.sistemahorarios.enums.EstadoExportacion;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.enums.GradoAcademico;
import org.uam.sistemahorarios.enums.Modalidad;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.enums.Sexo;
import org.uam.sistemahorarios.enums.TipoSalon;
import org.uam.sistemahorarios.enums.Turno;

@RestController
@RequestMapping("/api/metadata")
public class MetadataController {

    @GetMapping("/enums")
    public Map<String, Object> enums() {
        return Map.of(
                "roles", Rol.values(),
                "modalidades", Modalidad.values(),
                "turnos", Turno.values(),
                "diasSemana", DiaSemana.values(),
                "estadosVersion", EstadoVersion.values(),
                "estadosExportacion", EstadoExportacion.values(),
                "gradosAcademicos", GradoAcademico.values(),
                "estadosCiviles", EstadoCivil.values(),
                "sexos", Sexo.values(),
                "tiposSalon", TipoSalon.values()
        );
    }
}
