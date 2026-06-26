package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExportacionRequest(
        @NotBlank String horarioVersionId,
        @Size(max = 255) String nombreArchivo
) {
}
