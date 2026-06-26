package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AsignacionAulaRequest(
        @NotBlank String sesionClaseId,
        @NotBlank String salonId,
        @NotBlank @Size(max = 20) String estado
) {
}
