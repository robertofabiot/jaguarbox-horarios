package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record PeriodoAcademicoRequest(
        @NotNull @Min(2000) @Max(2100) Integer anio,
        @NotNull @Min(1) @Max(2) Integer semestre,
        @NotNull LocalDate fechaInicio,
        @NotNull LocalDate fechaFin
) {}
