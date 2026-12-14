package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.uam.sistemahorarios.repository.OfertaExternaRepository;

/**
 * Borrar una materia o una carrera-semestre borra también sus clases, todo o nada: si alguna no
 * se puede tocar, no se borra nada y se responde 409 con un mensaje por cada una. Los docentes
 * siguen sin borrarse mientras tengan clases.
 */
class BorradoConClasesIntegrationTest extends PruebaConSesion {

    /** Un semestre distinto por prueba: al azar a veces chocaba con uno ya creado. */
    private static final AtomicInteger SEMESTRE = new AtomicInteger(10);

    @Autowired
    private OfertaExternaRepository ofertaExternaRepository;

    private String admin;
    private String coordinadorInd;
    private String coordinadorSis;
    private String carrera;
    private int semestre;
    private String materia;
    private String docente;
    private String clase;

    @BeforeEach
    void setUp() throws Exception {
        admin = tokenAdmin();
        coordinadorInd = sesionCoordinador("IND");
        coordinadorSis = sesionCoordinador("SIS");
        String sufijo = String.valueOf(System.nanoTime() % 1_000_000_000L);

        semestre = SEMESTRE.incrementAndGet();
        carrera = crear(coordinadorInd, "/api/carreras",
                "{\"nombre\":\"Ingeniería Industrial\",\"codigo\":\"IND\",\"semestre\":" + semestre + "}");
        materia = crear(coordinadorInd, "/api/materias",
                "{\"codigo\":\"B" + sufijo + "\",\"nombre\":\"Ergonomía\",\"horasSemanales\":2,\"horasTotales\":32,"
                        + "\"modalidadTentativa\":\"PRESENCIAL\",\"nivelAcademico\":1}");
        docente = crear(admin, "/api/docentes",
                "{\"nombres\":\"Borrable\",\"apellidos\":\"Prueba\",\"correoInstitucional\":\"borrable-" + sufijo
                        + "@uam.edu.ni\",\"telefono\":\"5555-5555\",\"ultimoGradoAcad\":\"MAESTRIA\","
                        + "\"estadoCivil\":\"SOLTERO\",\"domicilio\":\"Managua\",\"sexo\":\"FEMENINO\"}");
        clase = crear(coordinadorInd, "/api/clases-programadas", claseJson(idVersionInicial("IND", semestre), carrera));
    }

    @Test
    void laMateriaSeBorraConSusClasesSiLoHaceElCoordinador() throws Exception {
        mockMvc.perform(con(get("/api/materias/" + materia + "/borrado"), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seBorran", hasSize(1)))
                .andExpect(jsonPath("$.seBorran[0]",
                        startsWith("Ergonomía, grupo 1 · Ingeniería Industrial (semestre " + semestre + ")")))
                .andExpect(jsonPath("$.seQuitan", hasSize(0)))
                .andExpect(jsonPath("$.materiasExternas", hasSize(0)))
                .andExpect(jsonPath("$.impedimentos", hasSize(0)));

        mockMvc.perform(con(delete("/api/materias/" + materia), coordinadorInd)).andExpect(status().isNoContent());

        mockMvc.perform(con(get("/api/materias/" + materia), coordinadorInd)).andExpect(status().isNotFound());
        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", idVersionInicial("IND", semestre)),
                        coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void elAdministradorNoBorraUnaMateriaConClases() throws Exception {
        mockMvc.perform(con(get("/api/materias/" + materia + "/borrado"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.impedimentos[0].codigo").value("CLASE_DE_OTRA_CARRERA"));

        mockMvc.perform(con(delete("/api/materias/" + materia), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("CLASE_DE_OTRA_CARRERA"))
                .andExpect(jsonPath("$[0].mensaje").isNotEmpty());

        mockMvc.perform(con(get("/api/materias/" + materia), admin)).andExpect(status().isOk());
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), admin)).andExpect(status().isOk());
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void unaClaseDeOtraCarreraImpideBorrarLaMateriaYNoSeBorraNada() throws Exception {
        asignarPlan(admin, idCarrera("SIS", 1), carrera);
        String claseSis = crear(coordinadorSis, "/api/clases-programadas", claseJson(idVersionInicial("SIS", 1), idCarrera("SIS", 1)));
        try {
            mockMvc.perform(con(delete("/api/materias/" + materia), coordinadorInd))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$[0].codigo").value("CLASE_DE_OTRA_CARRERA"))
                    .andExpect(jsonPath("$[0].mensaje").value(
                            org.hamcrest.Matchers.containsString("Ingeniería en Sistemas (semestre 1)")));

            mockMvc.perform(con(get("/api/materias/" + materia), coordinadorInd)).andExpect(status().isOk());
            mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd)).andExpect(status().isOk());
        } finally {
            mockMvc.perform(con(delete("/api/clases-programadas/" + claseSis), coordinadorSis));
        }
    }

    @Test
    void laCarreraSeBorraConSusClasesYSusMateriasExternas() throws Exception {
        asignarPlan(admin, carrera);
        crear(coordinadorInd, "/api/ofertas-externas",
                "{\"periodoAcademicoId\":\"" + idPeriodoActivo() + "\",\"carreraId\":\"" + carrera + "\","
                        + "\"materia\":\"Humanidades\",\"facultad\":\"Facultad de Humanidades\",\"grupos\":["
                        + "{\"numeroGrupo\":2,\"sesiones\":[{\"diaSemana\":\"LUNES\",\"horaInicio\":\"08:00\","
                        + "\"horaFin\":\"10:00\"}]}]}");

        mockMvc.perform(con(get("/api/carreras/" + carrera + "/borrado"), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seBorran", hasSize(1)))
                .andExpect(jsonPath("$.seBorran[0]", startsWith("Ergonomía, grupo 1 · ")))
                .andExpect(jsonPath("$.seQuitan", hasSize(0)))
                .andExpect(jsonPath("$.materiasExternas", hasItem(startsWith("Humanidades · "))))
                .andExpect(jsonPath("$.impedimentos", hasSize(0)));

        mockMvc.perform(con(delete("/api/carreras/" + carrera), coordinadorInd)).andExpect(status().isNoContent());

        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd)).andExpect(status().isNotFound());
        assertTrue(ofertaExternaRepository.findByCarreraId(UUID.fromString(carrera)).isEmpty());
        mockMvc.perform(con(get("/api/materias/" + materia + "/carreras"), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + carrera + "')]", hasSize(0)));
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void laConfirmacionDiceQueOtrasCarrerasDejanDeVerLaClaseQueSeBorra() throws Exception {
        String compartida = crear(coordinadorInd, "/api/clases-programadas",
                claseJson(idVersionInicial("IND", semestre), 3, "13:00", "15:00", carrera, idCarrera("SIS", 1)));
        try {
            mockMvc.perform(con(get("/api/carreras/" + carrera + "/borrado"), coordinadorInd))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.seBorran", hasItem(startsWith("Ergonomía, grupo 3 · "))))
                    .andExpect(jsonPath("$.seBorran", hasItem(org.hamcrest.Matchers.endsWith(
                            " · también la ve Ingeniería en Sistemas (semestre 1)"))))
                    .andExpect(jsonPath("$.seBorran", hasItem(org.hamcrest.Matchers.allOf(
                            startsWith("Ergonomía, grupo 1 · "),
                            org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("también"))))));
        } finally {
            mockMvc.perform(con(delete("/api/clases-programadas/" + compartida), coordinadorInd));
        }
    }

    @Test
    void laCarreraQueSoloTomaUnaClaseCompartidaLaSueltaYLaClaseSigueEnSuDuena() throws Exception {
        String sis = idCarrera("SIS", 1);
        String compartida = crear(coordinadorSis, "/api/clases-programadas",
                claseJson(idVersionInicial("SIS", 1), 2, "10:00", "12:00", sis, carrera));
        try {
            mockMvc.perform(con(get("/api/carreras/" + carrera + "/borrado"), coordinadorInd))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.seQuitan", hasSize(1)))
                    .andExpect(jsonPath("$.seQuitan[0]", startsWith("Ergonomía, grupo 2 · Ingeniería en Sistemas (semestre 1)")))
                    .andExpect(jsonPath("$.seBorran", hasSize(1)))
                    .andExpect(jsonPath("$.impedimentos", hasSize(0)));

            mockMvc.perform(con(delete("/api/carreras/" + carrera), coordinadorInd)).andExpect(status().isNoContent());

            String respuesta = mockMvc.perform(con(get("/api/clases-programadas/" + compartida), coordinadorSis))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            org.junit.jupiter.api.Assertions.assertEquals(
                    java.util.List.of(sis),
                    ((java.util.List<?>) JsonPath.read(respuesta, "$.carreras[*].id")).stream().map(Object::toString).toList());
            mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", idVersionInicial("SIS", 1)),
                            coordinadorSis))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(compartida)));
        } finally {
            mockMvc.perform(con(delete("/api/clases-programadas/" + compartida), coordinadorSis));
        }
    }

    @Test
    void elAdministradorSoloBorraUnaCarreraSinClases() throws Exception {
        mockMvc.perform(con(delete("/api/carreras/" + carrera), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("CLASE_DE_OTRA_CARRERA"));
        mockMvc.perform(con(get("/api/carreras/" + carrera), admin)).andExpect(status().isOk());

        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinadorInd)).andExpect(status().isNoContent());
        mockMvc.perform(con(delete("/api/carreras/" + carrera), admin)).andExpect(status().isNoContent());
        elListadoDeClasesSigueFuncionando();
    }

    @Test
    void elDecanoNoConsultaNiBorra() throws Exception {
        String decano = sesionDecano(idFia());
        mockMvc.perform(con(get("/api/materias/" + materia + "/borrado"), decano)).andExpect(status().isForbidden());
        mockMvc.perform(con(delete("/api/materias/" + materia), decano)).andExpect(status().isForbidden());
    }

    @Test
    void noSeBorraUnDocenteConClases() throws Exception {
        crearClaseConDocente();
        mockMvc.perform(con(delete("/api/docentes/" + docente), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("DOCENTE_CON_CLASES"));
        elListadoDeClasesSigueFuncionando();
    }

    /** La clase de setUp no tiene docente: esta sí, para probar que el borrado de docentes no cambió. */
    private void crearClaseConDocente() throws Exception {
        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinadorInd)).andExpect(status().isNoContent());
        clase = crear(coordinadorInd, "/api/clases-programadas",
                "{\"horarioVersionId\":\"" + idVersionInicial("IND", semestre) + "\",\"materiaId\":\"" + materia + "\","
                        + "\"docenteId\":\"" + docente + "\",\"carreraIds\":[\"" + carrera + "\"],"
                        + "\"numeroGrupo\":1,\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"SABADO\","
                        + "\"horaInicio\":\"07:00\",\"horaFin\":\"09:00\"}]}");
    }

    private String claseJson(String version, String... carreras) {
        return claseJson(version, 1, "07:00", "09:00", carreras);
    }

    private String claseJson(String version, int grupo, String inicio, String fin, String... carreras) {
        return "{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materia + "\","
                + "\"carreraIds\":[\"" + String.join("\",\"", carreras) + "\"],"
                + "\"numeroGrupo\":" + grupo + ",\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"SABADO\","
                + "\"horaInicio\":\"" + inicio + "\",\"horaFin\":\"" + fin + "\"}]}";
    }

    /** Fija el plan de la materia; el administrador manda la lista completa. */
    private void asignarPlan(String token, String... carreras) throws Exception {
        mockMvc.perform(con(put("/api/materias/" + materia + "/carreras"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"carreraIds\":[\"" + String.join("\",\"", carreras) + "\"]}"))
                .andExpect(status().isOk());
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
