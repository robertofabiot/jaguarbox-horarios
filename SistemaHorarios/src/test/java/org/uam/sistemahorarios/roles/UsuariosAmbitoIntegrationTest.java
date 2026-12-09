package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class UsuariosAmbitoIntegrationTest extends PruebaConSesion {

    @Test
    void elCoordinadorQuedaLigadoASuCarreraYFacultad() throws Exception {
        String token = sesionCoordinador("sis");

        mockMvc.perform(con(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("COORDINADOR"))
                .andExpect(jsonPath("$.codigoCarrera").value("SIS"))
                .andExpect(jsonPath("$.facultad.codigo").value("FIA"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void elDecanoQuedaLigadoASuFacultad() throws Exception {
        String token = sesionDecano(idFia());

        mockMvc.perform(con(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("DECANO"))
                .andExpect(jsonPath("$.facultad.codigo").value("FIA"))
                .andExpect(jsonPath("$.codigoCarrera").doesNotExist());
    }

    @Test
    void elLoginDevuelveElAmbito() throws Exception {
        String correo = "login-coordinador@uam.edu.ni";
        crear("{\"nombreCompleto\":\"Prueba\",\"correo\":\"" + correo + "\",\"password\":\"" + CLAVE
                + "\",\"rol\":\"COORDINADOR\",\"codigoCarrera\":\"IND\"}")
                ;
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoCarrera").value("IND"))
                .andExpect(jsonPath("$.facultadId").isNotEmpty());
    }

    @Test
    void unDecanoSinFacultadOUnCoordinadorSinCarreraValidaSeRechazan() throws Exception {
        crear("{\"nombreCompleto\":\"Prueba\",\"correo\":\"decano-sin@uam.edu.ni\",\"password\":\"" + CLAVE
                + "\",\"rol\":\"DECANO\"}")
                .andExpect(status().isBadRequest());
        crear("{\"nombreCompleto\":\"Prueba\",\"correo\":\"coord-sin@uam.edu.ni\",\"password\":\"" + CLAVE
                + "\",\"rol\":\"COORDINADOR\",\"codigoCarrera\":\"NOEXISTE\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void sinSesionMeResponde401() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions crear(String json) throws Exception {
        return mockMvc.perform(con(post("/api/usuarios"), tokenAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
