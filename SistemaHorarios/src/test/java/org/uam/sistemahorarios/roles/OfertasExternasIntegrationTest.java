package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Materias externas (#16): las que ofrece otra facultad. Cada coordinador registra los grupos que le encajan;
 * no son clases programadas, así que no se validan ni se exportan.
 */
class OfertasExternasIntegrationTest extends PruebaConSesion {

    private static final String MARTES_Y_GRUPO_7 =
            "{\"numeroGrupo\":7,\"docente\":\"Ana Ruiz\",\"sesiones\":[{\"diaSemana\":\"MARTES\",\"horaInicio\":\"14:00\",\"horaFin\":\"16:00\"}]}";
    private static final String LUNES_Y_MIERCOLES_GRUPO_5 =
            "{\"numeroGrupo\":5,\"sesiones\":[{\"diaSemana\":\"LUNES\",\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\"},"
                    + "{\"diaSemana\":\"MIERCOLES\",\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\"}]}";

    private String admin;
    private String coordinador;
    private String periodoId;
    private String carreraId;
    private String materia;
    private final List<String> creadas = new ArrayList<>();
    private String periodoNuevoId;

    @BeforeEach
    void setUp() throws Exception {
        admin = tokenAdmin();
        coordinador = sesionCoordinador("SIS");
        periodoId = idPeriodoActivo();
        carreraId = idCarrera("SIS", 1);
        materia = "Metodología " + UUID.randomUUID();
    }

    @AfterEach
    void limpiar() throws Exception {
        for (String id : creadas) {
            mockMvc.perform(con(delete("/api/ofertas-externas/" + id), coordinador));
        }
        if (periodoNuevoId != null) {
            mockMvc.perform(con(delete("/api/periodos-academicos/" + periodoNuevoId), admin));
        }
    }

    @Test
    void creaYListaConLosGruposEnElOrdenEnQueLlegaron() throws Exception {
        String id = crearOferta(coordinador, periodoId, carreraId, materia, MARTES_Y_GRUPO_7, LUNES_Y_MIERCOLES_GRUPO_5)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materia").value(materia))
                .andReturn().getResponse().getContentAsString();
        creadas.add(JsonPath.read(id, "$.id"));

        listar(coordinador, periodoId, carreraId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.materia == '" + materia + "')].facultad").value("Facultad de Humanidades"))
                .andExpect(jsonPath("$[?(@.materia == '" + materia + "')].grupos[0].numeroGrupo").value(7))
                .andExpect(jsonPath("$[?(@.materia == '" + materia + "')].grupos[0].docente").value("Ana Ruiz"))
                .andExpect(jsonPath("$[?(@.materia == '" + materia + "')].grupos[1].sesiones.length()").value(2))
                .andExpect(jsonPath("$[?(@.materia == '" + materia + "')].grupos[1].docente").value((Object) null))
                .andExpect(jsonPath("$[?(@.materia == '" + materia + "')].grupos[0].oferta").isEmpty());
    }

    @Test
    void noTocaLaValidacionDeLaExportacion() throws Exception {
        creadas.add(idDe(crearOferta(coordinador, periodoId, carreraId, materia, MARTES_Y_GRUPO_7)
                .andExpect(status().isOk())));

        String validacion = mockMvc.perform(con(get("/api/exportaciones/" + idVersionInicial("SIS", 1) + "/validacion"), coordinador))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertFalse(validacion.contains(materia));
    }

    @Test
    void actualizarReemplazaLosGruposYNoMueveElPeriodoNiLaCarrera() throws Exception {
        String id = idDe(crearOferta(coordinador, periodoId, carreraId, materia, MARTES_Y_GRUPO_7).andExpect(status().isOk()));
        creadas.add(id);
        String otraCarrera = segundoSemestre();

        mockMvc.perform(con(put("/api/ofertas-externas/" + id), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(UUID.randomUUID().toString(), otraCarrera, materia + " editada",
                                LUNES_Y_MIERCOLES_GRUPO_5,
                                "{\"numeroGrupo\":6,\"sesiones\":[{\"diaSemana\":\"VIERNES\",\"horaInicio\":\"10:00\",\"horaFin\":\"12:00\"}]}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materia").value(materia + " editada"))
                .andExpect(jsonPath("$.grupos.length()").value(2))
                .andExpect(jsonPath("$.grupos[0].numeroGrupo").value(5))
                .andExpect(jsonPath("$.grupos[1].numeroGrupo").value(6))
                .andExpect(jsonPath("$.periodoAcademico.id").value(periodoId))
                .andExpect(jsonPath("$.carrera.id").value(carreraId));
        listar(coordinador, periodoId, carreraId)
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].grupos.length()").value(2));
    }

    @Test
    void borrarLaQuitaDelListado() throws Exception {
        String id = idDe(crearOferta(coordinador, periodoId, carreraId, materia, MARTES_Y_GRUPO_7).andExpect(status().isOk()));

        mockMvc.perform(con(delete("/api/ofertas-externas/" + id), coordinador)).andExpect(status().isNoContent());

        listar(coordinador, periodoId, carreraId).andExpect(jsonPath("$[*].id", not(hasItem(id))));
    }

    @Test
    void rechazaLosSeisErroresDeValidacion() throws Exception {
        error("Agrega al menos un grupo.");
        error("El grupo 5 está repetido.", LUNES_Y_MIERCOLES_GRUPO_5, LUNES_Y_MIERCOLES_GRUPO_5);
        error("El grupo 3 no tiene horario.", "{\"numeroGrupo\":3,\"sesiones\":[]}");
        error("En el grupo 3, la hora de inicio debe ser anterior a la de fin.",
                "{\"numeroGrupo\":3,\"sesiones\":[{\"diaSemana\":\"LUNES\",\"horaInicio\":\"10:00\",\"horaFin\":\"10:00\"}]}");
        error("En el grupo 3, dos sesiones se cruzan el lunes.",
                "{\"numeroGrupo\":3,\"sesiones\":[{\"diaSemana\":\"LUNES\",\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\"},"
                        + "{\"diaSemana\":\"LUNES\",\"horaInicio\":\"09:00\",\"horaFin\":\"11:00\"}]}");

        creadas.add(idDe(crearOferta(coordinador, periodoId, carreraId, materia, MARTES_Y_GRUPO_7).andExpect(status().isOk())));
        crearOferta(coordinador, periodoId, carreraId, "  " + materia.toUpperCase() + " ", MARTES_Y_GRUPO_7)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("Ya registraste " + materia.toUpperCase() + " en este semestre."));
        // En otro semestre de la carrera sí se puede.
        creadas.add(idDe(crearOferta(coordinador, periodoId, segundoSemestre(), materia, MARTES_Y_GRUPO_7)
                .andExpect(status().isOk())));
    }

    @Test
    void soloLosCoordinadoresDeLaCarreraLaEditan() throws Exception {
        String id = idDe(crearOferta(coordinador, periodoId, carreraId, materia, MARTES_Y_GRUPO_7).andExpect(status().isOk()));
        creadas.add(id);
        String otroCoordinador = sesionCoordinador("IND");

        crearOferta(otroCoordinador, periodoId, carreraId, materia + "x", MARTES_Y_GRUPO_7).andExpect(status().isForbidden());
        mockMvc.perform(con(put("/api/ofertas-externas/" + id), otroCoordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(periodoId, carreraId, materia, MARTES_Y_GRUPO_7)))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(delete("/api/ofertas-externas/" + id), otroCoordinador)).andExpect(status().isForbidden());
        listar(otroCoordinador, periodoId, carreraId).andExpect(status().isForbidden());

        String decano = sesionDecano(idFia());
        listar(decano, periodoId, carreraId).andExpect(status().isOk());
        crearOferta(decano, periodoId, carreraId, materia + "d", MARTES_Y_GRUPO_7).andExpect(status().isForbidden());
        listar(admin, periodoId, carreraId).andExpect(status().isOk());
        crearOferta(admin, periodoId, carreraId, materia + "a", MARTES_Y_GRUPO_7).andExpect(status().isForbidden());
    }

    @Test
    void unPeriodoConMateriasExternasNoSeBorra() throws Exception {
        periodoNuevoId = JsonPath.read(mockMvc.perform(con(post("/api/periodos-academicos"), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":2089,\"semestre\":1,\"fechaInicio\":\"2089-03-01\",\"fechaFin\":\"2089-07-01\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
        String oferta = idDe(crearOferta(coordinador, periodoNuevoId, carreraId, materia, MARTES_Y_GRUPO_7)
                .andExpect(status().isOk()));

        mockMvc.perform(con(delete("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("PERIODO_CON_MATERIAS_EXTERNAS"))
                .andExpect(jsonPath("$[0].mensaje", containsString("Bórralas antes de borrar el período.")));

        mockMvc.perform(con(delete("/api/ofertas-externas/" + oferta), coordinador)).andExpect(status().isNoContent());
        mockMvc.perform(con(delete("/api/periodos-academicos/" + periodoNuevoId), admin)).andExpect(status().isNoContent());
        periodoNuevoId = null;
    }

    // --- ayudas ---

    /** Otro semestre de la misma carrera: el sembrado solo trae el primero. */
    private String segundoSemestre() throws Exception {
        try {
            return idCarrera("SIS", 2);
        } catch (IndexOutOfBoundsException sinSemestre) {
            mockMvc.perform(con(post("/api/carreras"), admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nombre\":\"Ingeniería en Sistemas\",\"codigo\":\"SIS\",\"semestre\":2}"))
                    .andExpect(status().isOk());
            return idCarrera("SIS", 2);
        }
    }

    private void error(String mensaje, String... grupos) throws Exception {
        crearOferta(coordinador, periodoId, carreraId, materia, grupos)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value(mensaje));
    }

    private ResultActions crearOferta(String token, String periodo, String carrera, String nombre, String... grupos) throws Exception {
        return mockMvc.perform(con(post("/api/ofertas-externas"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(periodo, carrera, nombre, grupos)));
    }

    private ResultActions listar(String token, String periodo, String carrera) throws Exception {
        return mockMvc.perform(con(get("/api/ofertas-externas"), token)
                .param("periodoId", periodo).param("carreraId", carrera));
    }

    private static String idDe(ResultActions respuesta) throws Exception {
        return JsonPath.read(respuesta.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String json(String periodo, String carrera, String nombre, String... grupos) {
        return "{\"periodoAcademicoId\":\"" + periodo + "\",\"carreraId\":\"" + carrera + "\",\"materia\":\"" + nombre
                + "\",\"codigo\":\"\",\"facultad\":\"Facultad de Humanidades\",\"grupos\":[" + String.join(",", grupos) + "]}";
    }
}
