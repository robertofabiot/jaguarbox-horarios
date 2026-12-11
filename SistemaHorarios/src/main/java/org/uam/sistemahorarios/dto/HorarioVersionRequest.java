package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.uam.sistemahorarios.enums.EstadoVersion;

/**
 * @param usuarioId solo se usa con la seguridad apagada, para saber quién crea la versión. Con
 *                  sesión, el usuario es siempre el de la sesión y este campo se ignora.
 */
public record HorarioVersionRequest(
        String usuarioId,
        @NotBlank String periodoAcademicoId,
        String carreraId,
        @Min(1) Integer numeroVersion,
        EstadoVersion estado,
        @Size(max = 255) String observaciones
) {
}
