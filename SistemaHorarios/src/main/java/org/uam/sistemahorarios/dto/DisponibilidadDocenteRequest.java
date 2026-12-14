package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotNull;

public record DisponibilidadDocenteRequest(@NotNull Boolean disponible) {
}
