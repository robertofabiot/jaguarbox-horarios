package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * El grupo de cada clase es una entidad con su número y sus estudiantes (#11), y las sesiones
 * guardan el salón asignado (#4). Cada prueba trabaja en un semestre de Industrial propio, que se
 * borra al final con sus clases.
 */
class GruposYAulasIntegrationTest extends PruebaConSesion {

    private static final AtomicInteger SEMESTRE = new AtomicInteger(40);

    private String admin;
    private String coordinadorInd;
    private String carrera;
    private String version;
    private String materia;

    @BeforeEach
    void setUp() throws Exception {
        admin = tokenAdmin();
        coordinadorInd = sesionCoordinador("IND");
        int semestre = SEMESTRE.incrementAndGet();
        carrera = idDe(mockMvc.perform(con(post("/api/carreras"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Ingeniería Industrial\",\"codigo\":\"IND\",\"semestre\":" + semestre + "}")));
        version = idVersionInicial("IND", semestre);
        materia = idDe(mockMvc.perform(con(post("/api/materias"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"G" + System.nanoTime() % 1_000_000_000L + "\",\"nombre\":\"Materia de grupos\","
                        + "\"horasSemanales\":2,\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\","
                        + "\"nivelAcademico\":1}")));
    }

    @AfterEach
    void limpiar() throws Exception {
        // Borrar el semestre se lleva sus clases y sus versiones.
        mockMvc.perform(con(delete("/api/carreras/" + carrera), coordinadorInd));
        mockMvc.perform(con(delete("/api/materias/" + materia), coordinadorInd));
    }

    @Test
    void elGrupoTraeSuNumeroYSusEstudiantes() throws Exception {
        String clase = idDe(crearClase(2, 35, sesion("LUNES", "08:00", "10:00")));

        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grupo.numero").value(2))
                .andExpect(jsonPath("$.grupo.cantidadEstudiantes").value(35))
                .andExpect(jsonPath("$.numeroGrupo").value(2));
        String grupoId = JsonPath.read(mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andReturn().getResponse().getContentAsString(), "$.grupo.id");

        mockMvc.perform(con(put("/api/clases-programadas/" + clase), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claseJson(2, 40, sesion("LUNES", "08:00", "10:00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grupo.id").value(grupoId))
                .andExpect(jsonPath("$.grupo.cantidadEstudiantes").value(40));

        String sinEstudiantes = idDe(crearClase(3, null, sesion("MARTES", "08:00", "10:00")));
        mockMvc.perform(con(get("/api/clases-programadas/" + sinEstudiantes), coordinadorInd))
                .andExpect(jsonPath("$.grupo.numero").value(3))
                .andExpect(jsonPath("$.grupo.cantidadEstudiantes").value(nullValue()));

        crearClase(4, -1, sesion("MIERCOLES", "08:00", "10:00")).andExpect(status().isBadRequest());
    }

    @Test
    void duplicarUnaVersionCopiaElGrupo() throws Exception {
        crearClase(2, 35, sesion("LUNES", "08:00", "10:00")).andExpect(status().isOk());

        String copia = idDe(mockMvc.perform(con(post("/api/horario-versiones/" + version + "/duplicar"), coordinadorInd)));
        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", copia), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].grupo.numero").value(2))
                .andExpect(jsonPath("$[0].grupo.cantidadEstudiantes").value(35))
                .andExpect(jsonPath("$[0].numeroGrupo").value(2));
    }

    @Test
    void losTurnosYaNoSalenEnLosCatalogos() throws Exception {
        mockMvc.perform(con(get("/api/metadata/enums"), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turnos").doesNotExist());
    }

    // ---- ayudas ----

    private ResultActions crearClase(int grupo, Integer estudiantes, String... sesiones) throws Exception {
        return mockMvc.perform(con(post("/api/clases-programadas"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content(claseJson(grupo, estudiantes, sesiones)));
    }

    private String claseJson(int grupo, Integer estudiantes, String... sesiones) {
        return "{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materia + "\","
                + "\"carreraIds\":[\"" + carrera + "\"],\"numeroGrupo\":" + grupo + ","
                + (estudiantes == null ? "" : "\"cantidadEstudiantes\":" + estudiantes + ",")
                + "\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[" + String.join(",", sesiones) + "]}";
    }

    private static String sesion(String dia, String inicio, String fin) {
        return "{\"diaSemana\":\"" + dia + "\",\"horaInicio\":\"" + inicio + "\",\"horaFin\":\"" + fin + "\"}";
    }

    private static String idDe(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
    }
}
