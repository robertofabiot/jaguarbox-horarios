package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CatalogoDeCarrerasIntegrationTest extends PruebaConSesion {

    @Test
    void elCoordinadorAgregaSemestresDeSuCarreraConLaMismaFacultad() throws Exception {
        mockMvc.perform(con(post("/api/carreras"), sesionCoordinador("SIS"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ingeniería en Sistemas\",\"codigo\":\"SIS\",\"semestre\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facultad.codigo").value("FIA"));
    }

    @Test
    void elCoordinadorNoTocaLosSemestresDeOtraCarrera() throws Exception {
        String coordinador = sesionCoordinador("SIS");
        mockMvc.perform(con(post("/api/carreras"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ingeniería Industrial\",\"codigo\":\"IND\",\"semestre\":6}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(put("/api/carreras/" + idCarrera("IND", 1)), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ingeniería Industrial\",\"codigo\":\"IND\",\"semestre\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorCreaCualquierCarrera() throws Exception {
        mockMvc.perform(con(post("/api/carreras"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Arquitectura\",\"codigo\":\"ARQ\",\"semestre\":1}"))
                .andExpect(status().isOk());
    }
}
