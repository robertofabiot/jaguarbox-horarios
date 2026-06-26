package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.uam.sistemahorarios.enums.Turno;

public record GrupoRequest(
        @NotNull @Min(1) Integer codigo,
        @NotBlank String carreraId,
        @NotNull @Min(1) Integer nivelAcademico,
        @NotNull Turno turnoPreferido,
        @Min(0) Integer cantidadEstudiantes,
        Boolean activo
) {
}
