package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Pattern;

/** Color del docente en #RRGGBB, o null para volver al color calculado. */
public record ColorDocenteRequest(
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color debe tener el formato #RRGGBB.") String color
) {}
