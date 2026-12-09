package org.uam.sistemahorarios.dto;

import org.uam.sistemahorarios.enums.Rol;

public record AuthResponse(
        String token,
        String tipo,
        String usuarioId,
        String nombreCompleto,
        String correo,
        Rol rol,
        String facultadId,
        String codigoCarrera
) {
}
