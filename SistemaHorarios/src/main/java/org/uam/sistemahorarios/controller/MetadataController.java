package org.uam.sistemahorarios.controller;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.dto.OpcionEnum;
import org.uam.sistemahorarios.enums.ConEtiqueta;
import org.uam.sistemahorarios.enums.DiaSemana;
import org.uam.sistemahorarios.enums.EstadoCivil;
import org.uam.sistemahorarios.enums.EstadoClase;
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
    public Map<String, List<OpcionEnum>> enums() {
        Map<String, List<OpcionEnum>> catalogos = new LinkedHashMap<>();
        catalogos.put("roles", opciones(Rol.values()));
        catalogos.put("modalidades", opciones(Modalidad.values()));
        catalogos.put("turnos", opciones(Turno.values()));
        catalogos.put("diasSemana", opciones(DiaSemana.values()));
        catalogos.put("estadosVersion", opciones(EstadoVersion.values()));
        catalogos.put("estadosExportacion", opciones(EstadoExportacion.values()));
        catalogos.put("gradosAcademicos", opciones(GradoAcademico.values()));
        catalogos.put("estadosCiviles", opciones(EstadoCivil.values()));
        catalogos.put("sexos", opciones(Sexo.values()));
        catalogos.put("tiposSalon", opciones(TipoSalon.values()));
        catalogos.put("estadosClase", opciones(EstadoClase.values()));
        return catalogos;
    }

    private static <E extends Enum<E> & ConEtiqueta> List<OpcionEnum> opciones(E[] valores) {
        return Arrays.stream(valores).map(v -> new OpcionEnum(v.name(), v.getEtiqueta())).toList();
    }
}
