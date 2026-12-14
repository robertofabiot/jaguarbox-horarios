package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class EdicionDeClasesIntegrationTest extends PruebaConSesion {

    private static final AtomicInteger GRUPO = new AtomicInteger(10);

    private String coordinadorSis;
    private String coordinadorInd;
    private String materiaId;
    private String sis;
    private String ind;

    @BeforeEach
    void setUp() throws Exception {
        coordinadorSis = sesionCoordinador("SIS");
        coordinadorInd = sesionCoordinador("IND");
        sis = idCarrera("SIS", 1);
        ind = idCarrera("IND", 1);
        String materia = mockMvc.perform(con(post("/api/materias"), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"M" + System.nanoTime() % 1_000_000_000L + "\",\"nombre\":\"Materia de prueba\","
                                + "\"horasSemanales\":4,\"horasTotales\":64,\"modalidadTentativa\":\"PRESENCIAL\","
                                + "\"nivelAcademico\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        materiaId = JsonPath.read(materia, "$.id");
    }

    @Test
    void laClaseGuardaQuienLaCreo() throws Exception {
        crearClase(coordinadorSis, sis)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creadoPor.codigoCarrera").value("SIS"));
    }

    @Test
    void laClaseYLaMateriaYaNoTraenLosCamposQuitados() throws Exception {
        String id = idDe(crearClase(coordinadorSis, sis));

        mockMvc.perform(con(get("/api/clases-programadas/" + id), coordinadorSis))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueada").doesNotExist());
        mockMvc.perform(con(get("/api/materias/" + materiaId), coordinadorSis))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.esIntocable").doesNotExist());
    }

    @Test
    void unCoordinadorNoCreaClasesSoloParaOtraCarrera() throws Exception {
        crearClase(coordinadorSis, ind).andExpect(status().isForbidden());
    }

    @Test
    void unCoordinadorNoTocaLasClasesDeOtraCarrera() throws Exception {
        String id = idDe(crearClase(coordinadorSis, sis));

        mockMvc.perform(con(delete("/api/clases-programadas/" + id), coordinadorInd))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaClaseCompartidaLaEditanLosCoordinadoresDeSuCarreraDuena() throws Exception {
        int grupo = GRUPO.incrementAndGet();
        String id = idDe(crearClase(coordinadorSis, grupo, sis, ind));

        mockMvc.perform(con(put("/api/clases-programadas/" + id), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(grupo, "MARTES", sis, ind)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detalles[0]").value(
                        "Esta clase es del horario de Ingeniería en Sistemas (semestre 1): solo su coordinador puede modificarla."));
        // Otro coordinador de Sistemas, que no la creó, también la edita y la borra.
        String asistente = sesionCoordinador("SIS");
        String editada = mockMvc.perform(con(put("/api/clases-programadas/" + id), asistente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(grupo, "MIERCOLES", sis, ind)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaModificacion").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        // Se guarda el último que la editó, sin perder quién la creó.
        String creador = JsonPath.read(editada, "$.creadoPor.id");
        String editor = JsonPath.read(editada, "$.modificadoPor.id");
        org.junit.jupiter.api.Assertions.assertNotEquals(creador, editor);
        mockMvc.perform(con(put("/api/clases-programadas/" + id), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(grupo, "MARTES", sis, ind)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modificadoPor.id").value(creador));
        mockMvc.perform(con(delete("/api/clases-programadas/" + id), asistente))
                .andExpect(status().isNoContent());
    }

    private ResultActions crearClase(String token, String... carreras) throws Exception {
        return crearClase(token, GRUPO.incrementAndGet(), carreras);
    }

    private ResultActions crearClase(String token, int grupo, String... carreras) throws Exception {
        return mockMvc.perform(con(post("/api/clases-programadas"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(clase(grupo, "SABADO", carreras)));
    }

    /** La clase va en la versión de la primera carrera, que es su dueña. */
    private String clase(int grupo, String dia, String... carreras) throws Exception {
        String version = idVersionInicial(carreras[0].equals(ind) ? "IND" : "SIS", 1);
        return "{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materiaId + "\","
                + "\"carreraIds\":[\"" + String.join("\",\"", carreras) + "\"],\"numeroGrupo\":" + grupo + ","
                + "\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"" + dia + "\","
                + "\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\"}]}";
    }

    private String idDe(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
    }
}
