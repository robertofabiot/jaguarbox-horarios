package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotBlank;

public record PeriodoActivoRequest(@NotBlank String periodoAcademicoId) {}
