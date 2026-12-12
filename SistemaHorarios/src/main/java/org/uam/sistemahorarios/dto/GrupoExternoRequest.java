package org.uam.sistemahorarios.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record GrupoExternoRequest(
        @NotNull @Min(1) Integer numeroGrupo,
        @Size(max = 150) String docente,
        @NotNull @Valid List<SesionClaseRequest> sesiones
) {
}
