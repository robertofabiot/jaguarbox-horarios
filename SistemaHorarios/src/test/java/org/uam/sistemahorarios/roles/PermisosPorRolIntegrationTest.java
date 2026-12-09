package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class PermisosPorRolIntegrationTest extends PruebaConSesion {

    @Test
    void soloElAdministradorManejaCuentas() throws Exception {
        mockMvc.perform(con(get("/api/usuarios"), tokenAdmin())).andExpect(status().isOk());
        mockMvc.perform(con(get("/api/usuarios"), sesionCoordinador("SIS"))).andExpect(status().isForbidden());
        mockMvc.perform(con(get("/api/usuarios"), sesionDecano(idFia()))).andExpect(status().isForbidden());
    }

    @Test
    void soloElAdministradorCreaFacultadesPeroTodosLasVen() throws Exception {
        String coordinador = sesionCoordinador("SIS");
        mockMvc.perform(con(get("/api/facultades"), coordinador)).andExpect(status().isOk());
        mockMvc.perform(con(post("/api/facultades"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Otra\",\"codigo\":\"OTRA\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elDecanoSoloLee() throws Exception {
        String decano = sesionDecano(idFia());
        mockMvc.perform(con(get("/api/materias"), decano)).andExpect(status().isOk());
        mockMvc.perform(con(post("/api/materias"), decano)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(post("/api/clases-programadas"), decano)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(get("/api/exportaciones/" + UUID.randomUUID() + "/archivo"), decano)
                        .param("carreraId", UUID.randomUUID().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorNoArmaHorarios() throws Exception {
        mockMvc.perform(con(post("/api/clases-programadas"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(post("/api/horario-versiones/" + UUID.randomUUID() + "/duplicar"), tokenAdmin()))
                .andExpect(status().isForbidden());
    }

    @Test
    void elCoordinadorPuedeEditarCatalogos() throws Exception {
        mockMvc.perform(con(post("/api/materias"), sesionCoordinador("SIS"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"BD" + (System.nanoTime() % 100000) + "\",\"nombre\":\"Bases de datos\","
                                + "\"horasSemanales\":4,\"horasTotales\":64,\"modalidadTentativa\":\"PRESENCIAL\","
                                + "\"esIntocable\":false,\"nivelAcademico\":3}"))
                .andExpect(status().isOk());
    }
}
