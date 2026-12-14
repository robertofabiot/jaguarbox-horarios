package org.uam.sistemahorarios.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.uam.sistemahorarios.enums.Modalidad;

public record ClaseProgramadaRequest(
        @NotBlank String horarioVersionId,
        String docenteId,
        @NotBlank String materiaId,
        @NotEmpty List<String> carreraIds,
        @NotNull Integer numeroGrupo,
        @Min(0) Integer cantidadEstudiantes,
        @NotNull Modalidad modalidadAsignada,
        @Size(max = 255) String observaciones,
        @Size(max = 255) String justificacionBloqueo,
        @NotEmpty List<@Valid SesionClaseRequest> sesiones
) {
}
