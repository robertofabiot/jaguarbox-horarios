package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Datos sembrados: Cálculo y Física (Industrial y Sistemas), Programación (solo Sistemas)
 * y Diseño de Planta (solo Industrial). Otras pruebas agregan clases a la misma versión,
 * así que se revisa qué materias aparecen y no cuántas.
 */
class LecturaDeHorariosIntegrationTest extends PruebaConSesion {

    @Test
    void elCoordinadorSoloVeLasClasesDeSuCarrera() throws Exception {
        mockMvc.perform(con(get("/api/clases-programadas"), sesionCoordinador("SIS"))
                        .param("horarioVersionId", idVersionInicial()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].materia.nombre", hasItem("Programación")))
                .andExpect(jsonPath("$[*].materia.nombre", not(hasItem("Diseño de Planta"))));
    }

    @Test
    void elCoordinadorNoPuedePedirElHorarioDeOtraCarrera() throws Exception {
        mockMvc.perform(con(get("/api/clases-programadas"), sesionCoordinador("SIS"))
                        .param("horarioVersionId", idVersionInicial())
                        .param("carreraId", idCarrera("IND", 1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void elDecanoVeLasCarrerasDeSuFacultad() throws Exception {
        mockMvc.perform(con(get("/api/clases-programadas"), sesionDecano(idFia()))
                        .param("horarioVersionId", idVersionInicial("IND", 1))
                        .param("carreraId", idCarrera("IND", 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].materia.nombre", hasItem("Diseño de Planta")));
    }

    @Test
    void elDecanoDeOtraFacultadNoVeNada() throws Exception {
        String respuesta = mockMvc.perform(con(post("/api/facultades"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Facultad de Medicina " + System.nanoTime() + "\",\"codigo\":\"FM"
                                + (System.nanoTime() % 10000) + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String decano = sesionDecano(JsonPath.read(respuesta, "$.id"));

        mockMvc.perform(con(get("/api/clases-programadas"), decano)
                        .param("horarioVersionId", idVersionInicial()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(con(get("/api/exportaciones/" + idVersionInicial() + "/validacion"), decano)
                        .param("carreraId", idCarrera("SIS", 1)))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorVeTodo() throws Exception {
        mockMvc.perform(con(get("/api/clases-programadas"), tokenAdmin())
                        .param("horarioVersionId", idVersionInicial()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].materia.nombre", hasItem("Programación")));
        mockMvc.perform(con(get("/api/clases-programadas"), tokenAdmin())
                        .param("horarioVersionId", idVersionInicial("IND", 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].materia.nombre", hasItem("Diseño de Planta")));
    }
}
