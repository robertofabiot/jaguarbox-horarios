package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ConfiguracionRequest(@NotNull @Min(1) Integer diasAlertaEnviado) {}
