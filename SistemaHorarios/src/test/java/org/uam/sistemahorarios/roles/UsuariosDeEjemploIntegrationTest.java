package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class UsuariosDeEjemploIntegrationTest extends PruebaConSesion {

    @Test
    void hayUnUsuarioDeCadaRol() throws Exception {
        mockMvc.perform(con(get("/api/auth/me"), token("decano@uam.edu.ni", CLAVE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("DECANO"))
                .andExpect(jsonPath("$.facultad.codigo").value("FIA"));
        mockMvc.perform(con(get("/api/auth/me"), token("coordinador.ind@uam.edu.ni", CLAVE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoCarrera").value("IND"));
    }

    @Test
    void lasClasesDeEjemploTienenQuienLasCreo() throws Exception {
        mockMvc.perform(con(get("/api/clases-programadas"), token("coordinador.sis@uam.edu.ni", CLAVE))
                        .param("horarioVersionId", idVersionInicial()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.materia.codigo == 'PROG101')].creadoPor.correo",
                        hasItem("coordinador.sis@uam.edu.ni")));
    }
}
