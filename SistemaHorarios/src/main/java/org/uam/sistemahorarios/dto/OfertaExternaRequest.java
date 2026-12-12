package org.uam.sistemahorarios.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record OfertaExternaRequest(
        @NotNull UUID periodoAcademicoId,
        @NotNull UUID carreraId,
        @NotBlank @Size(max = 150) String materia,
        @Size(max = 20) String codigo,
        @NotBlank @Size(max = 150) String facultad,
        @NotNull @Valid List<GrupoExternoRequest> grupos
) {
}
