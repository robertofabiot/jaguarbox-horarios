package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Plan sembrado: Programación (SIS), Cálculo y Física (SIS e IND), Diseño de Planta (IND).
 */
class PlanDeMateriasIntegrationTest extends PruebaConSesion {

    @Test
    void seListanLasMateriasDelPlanDeUnaCarrera() throws Exception {
        mockMvc.perform(con(get("/api/materias"), tokenAdmin()).param("carreraId", idCarrera("SIS", 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", hasItem("Programación")))
                .andExpect(jsonPath("$[*].nombre", hasItem("Cálculo")))
                .andExpect(jsonPath("$[*].nombre", not(hasItem("Diseño de Planta"))));
    }

    @Test
    void elCoordinadorNoEditaMateriasDelPlanDeOtraCarrera() throws Exception {
        String id = idMateria("DIS101");
        mockMvc.perform(con(put("/api/materias/" + id), sesionCoordinador("SIS"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(materia("DIS101", 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void elCoordinadorSoloCambiaLosSemestresDeSuCarreraEnElPlan() throws Exception {
        String sis = idCarrera("SIS", 1);
        String ind = idCarrera("IND", 1);
        String codigo = "PL" + System.nanoTime() % 1_000_000_000L;
        String id = JsonPath.read(mockMvc.perform(con(post("/api/materias"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(materia(codigo, 1)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(con(put("/api/materias/" + id + "/carreras"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"carreraIds\":[\"" + sis + "\",\"" + ind + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", containsInAnyOrder("SIS", "IND")));

        String coordinador = sesionCoordinador("SIS");
        // Quitarla del plan de Sistemas no la quita del de Industrial.
        mockMvc.perform(con(put("/api/materias/" + id + "/carreras"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"carreraIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", contains("IND")));
        // Y no puede agregarla al plan de otra carrera.
        mockMvc.perform(con(put("/api/materias/" + id + "/carreras"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"carreraIds\":[\"" + ind + "\"]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(get("/api/materias/" + id + "/carreras"), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", contains("IND")));
    }

    private String idMateria(String codigo) throws Exception {
        String materias = mockMvc.perform(con(get("/api/materias"), tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(materias, "$[?(@.codigo == '" + codigo + "')].id");
        return ids.get(0);
    }

    private static String materia(String codigo, int nivel) {
        return "{\"codigo\":\"" + codigo + "\",\"nombre\":\"Materia " + codigo + "\",\"horasSemanales\":4,"
                + "\"horasTotales\":64,\"modalidadTentativa\":\"PRESENCIAL\",\"esIntocable\":false,"
                + "\"nivelAcademico\":" + nivel + "}";
    }
}
