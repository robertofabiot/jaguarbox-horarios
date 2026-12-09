package org.uam.sistemahorarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.uam.sistemahorarios.enums.Rol;

public record UsuarioRequest(
        @NotBlank @Size(max = 100) String nombreCompleto,
        @Email @NotBlank @Size(max = 100) String correo,
        @NotBlank @Size(min = 6, max = 100) String password,
        Boolean activo,
        @NotNull Rol rol,
        String facultadId,
        @Size(max = 20) String codigoCarrera
) {
}
