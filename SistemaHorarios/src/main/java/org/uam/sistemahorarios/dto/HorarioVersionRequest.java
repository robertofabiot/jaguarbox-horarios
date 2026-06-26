package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.uam.sistemahorarios.enums.EstadoVersion;

public record HorarioVersionRequest(
        @NotBlank String usuarioId,
        @NotBlank String periodoAcademicoId,
        @Min(1) Integer numeroVersion,
        EstadoVersion estado,
        @Size(max = 255) String observaciones
) {
}
