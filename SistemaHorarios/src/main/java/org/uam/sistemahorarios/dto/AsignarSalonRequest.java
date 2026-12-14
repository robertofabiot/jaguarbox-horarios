package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AsignarSalonRequest(@NotNull UUID salonId) {
}
