package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Materias, docentes y carreras se borran de forma lógica. Si alguna clase activa los usa, el
 * borrado se bloquea: si no, la clase queda apuntando a algo que ya no se puede cargar y el
 * listado de clases falla para todos.
 */
class BorradoConClasesIntegrationTest extends PruebaConSesion {

    /** Un semestre distinto por prueba: al azar a veces chocaba con uno ya creado. */
    private static final AtomicInteger SEMESTRE = new AtomicInteger(10);

    private String admin;
    private String coordinadorInd;
    private String carrera;
    private int semestre;
    private String materia;
    private String docente;
    private String clase;

    @BeforeEach
    void setUp() throws Exception {
        admin = tokenAdmin();
        coordinadorInd = sesionCoordinador("IND");
        String sufijo = String.valueOf(System.nanoTime() % 1_000_000_000L);

        semestre = SEMESTRE.incrementAndGet();
        carrera = crear(coordinadorInd, "/api/carreras",
                "{\"nombre\":\"Ingeniería Industrial\",\"codigo\":\"IND\",\"semestre\":" + semestre + "}");
        materia = crear(coordinadorInd, "/api/materias",
                "{\"codigo\":\"B" + sufijo + "\",\"nombre\":\"Ergonomía\",\"horasSemanales\":2,\"horasTotales\":32,"
                        + "\"modalidadTentativa\":\"PRESENCIAL\",\"esIntocable\":false,\"nivelAcademico\":1}");
        docente = crear(admin, "/api/docentes",
                "{\"nombres\":\"Borrable\",\"apellidos\":\"Prueba\",\"correoInstitucional\":\"borrable-" + sufijo
                        + "@uam.edu.ni\",\"telefono\":\"5555-5555\",\"ultimoGradoAcad\":\"MAESTRIA\","
                        + "\"estadoCivil\":\"SOLTERO\",\"domicilio\":\"Managua\",\"sexo\":\"FEMENINO\"}");
        clase = crear(coordinadorInd, "/api/clases-programadas",
                "{\"horarioVersionId\":\"" + idVersionInicial("IND", semestre) + "\",\"materiaId\":\"" + materia + "\","
                        + "\"docenteId\":\"" + docente + "\",\"carreraIds\":[\"" + carrera + "\"],"
                        + "\"numeroGrupo\":1,\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"SABADO\","
                        + "\"horaInicio\":\"07:00\",\"horaFin\":\"09:00\"}]}");
    }

    @Test
    void noSeBorraUnaMateriaConClases() throws Exception {
        mockMvc.perform(con(delete("/api/materias/" + materia), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("MATERIA_CON_CLASES"))
                .andExpect(jsonPath("$[0].mensaje").isNotEmpty());
        mockMvc.perform(con(get("/api/materias/" + materia), admin)).andExpect(status().isOk());
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void noSeBorraUnDocenteConClases() throws Exception {
        mockMvc.perform(con(delete("/api/docentes/" + docente), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("DOCENTE_CON_CLASES"));
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void noSeBorraUnaCarreraConClases() throws Exception {
        mockMvc.perform(con(delete("/api/carreras/" + carrera), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("CARRERA_CON_CLASES"));
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void sinClasesSeBorranNormalmente() throws Exception {
        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinadorInd))
                .andExpect(status().isNoContent());

        mockMvc.perform(con(delete("/api/materias/" + materia), admin)).andExpect(status().isNoContent());
        mockMvc.perform(con(delete("/api/docentes/" + docente), admin)).andExpect(status().isNoContent());
        mockMvc.perform(con(delete("/api/carreras/" + carrera), admin)).andExpect(status().isNoContent());
        elListadoDeClasesSigueFuncionando();
    }

    private void elListadoDeClasesSigueFuncionando() throws Exception {
        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", idVersionInicial("IND", 1)), admin))
                .andExpect(status().isOk());
    }

    private String crear(String token, String ruta, String json) throws Exception {
        String respuesta = mockMvc.perform(con(post(ruta), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.id");
    }
}
