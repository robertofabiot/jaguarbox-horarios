package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotNull;
import org.uam.sistemahorarios.enums.EstadoVersion;

public record CambioEstadoVersionRequest(@NotNull EstadoVersion estado) {
}
