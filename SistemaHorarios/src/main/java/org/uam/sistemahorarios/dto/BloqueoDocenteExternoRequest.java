package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import org.uam.sistemahorarios.enums.DiaSemana;

public record BloqueoDocenteExternoRequest(
        @NotBlank String docenteId,
        @NotNull DiaSemana diaSemana,
        @NotNull LocalTime horaInicio,
        @NotNull LocalTime horaFin,
        @Size(max = 100) String carreraOrigen,
        @Size(max = 255) String observacion
) {
}
