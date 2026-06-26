package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import org.uam.sistemahorarios.enums.DiaSemana;

public record SesionClaseRequest(
        @NotNull DiaSemana diaSemana,
        @NotNull LocalTime horaInicio,
        @NotNull LocalTime horaFin
) {
}
