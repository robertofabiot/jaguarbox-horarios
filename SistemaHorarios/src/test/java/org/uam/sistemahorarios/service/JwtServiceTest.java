package org.uam.sistemahorarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.Rol;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(new ObjectMapper());
    private final Usuario usuario = new Usuario();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secret", "secreto-de-prueba-suficientemente-largo");
        ReflectionTestUtils.setField(jwtService, "expirationMinutes", 60L);
        usuario.setId(UUID.randomUUID());
        usuario.setCorreo("coordinador@uam.edu.ni");
        usuario.setRol(Rol.COORDINADOR);
    }

    @Test
    void validaUnTokenGeneradoPorElServicio() {
        var payload = jwtService.validar(jwtService.generarToken(usuario));

        assertThat(payload).containsEntry("sub", usuario.getId().toString())
                .containsEntry("rol", "COORDINADOR");
    }

    @Test
    void rechazaUnTokenConElRolAlterado() {
        String[] partes = jwtService.generarToken(usuario).split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8)
                .replace("COORDINADOR", "ADMINISTRADOR");
        String alterado = partes[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8))
                + "." + partes[2];

        assertThatThrownBy(() -> jwtService.validar(alterado)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaUnTokenVencido() {
        ReflectionTestUtils.setField(jwtService, "expirationMinutes", -1L);
        String vencido = jwtService.generarToken(usuario);

        assertThatThrownBy(() -> jwtService.validar(vencido)).isInstanceOf(IllegalArgumentException.class);
    }
}
