package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * Semestres de carrera en cuyo plan va una materia.
 */
public record PlanMateriaRequest(@NotNull List<UUID> carreraIds) {
}
