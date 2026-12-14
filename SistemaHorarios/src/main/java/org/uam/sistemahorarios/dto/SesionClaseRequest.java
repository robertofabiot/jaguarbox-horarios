package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import java.util.UUID;
import org.uam.sistemahorarios.enums.DiaSemana;

/**
 * Una sesión de una clase (o de un grupo externo).
 *
 * @param id al editar una clase, el id de la sesión que se cambia; null para una sesión nueva. Así
 *           la sesión conserva su salón aunque cambie de día u hora. Las materias externas lo ignoran.
 */
public record SesionClaseRequest(
        @NotNull DiaSemana diaSemana,
        @NotNull LocalTime horaInicio,
        @NotNull LocalTime horaFin,
        UUID id
) {
}
