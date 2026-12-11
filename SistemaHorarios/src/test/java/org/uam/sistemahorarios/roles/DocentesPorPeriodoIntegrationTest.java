package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.repository.DocentePeriodoRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;

/**
 * Disponibilidad de los docentes por período (#17): sin lista todos están disponibles; con lista,
 * solo los que vienen en ella. Las clases con un docente no disponible se quedan, pero no se exportan.
 */
class DocentesPorPeriodoIntegrationTest extends PruebaConSesion {

    @Autowired
    private DocentePeriodoRepository docentePeriodoRepository;
    @Autowired
    private PeriodoAcademicoRepository periodoAcademicoRepository;

    private String admin;
    private String coordinador;
    private String periodoNuevoId;
    private String periodoActivoId;

    @BeforeEach
    void setUp() throws Exception {
        admin = tokenAdmin();
        coordinador = sesionCoordinador("SIS");
        periodoActivoId = idPeriodoActivo();
    }

    /** Otras pruebas crean clases con docentes: el período activo vuelve a no tener lista. */
    @AfterEach
    void restaurar() throws Exception {
        docentePeriodoRepository.borrarDelPeriodo(UUID.fromString(periodoActivoId));
        PeriodoAcademico activo = periodoAcademicoRepository.findById(UUID.fromString(periodoActivoId)).orElseThrow();
        activo.setListaDocentesImportada(false);
        periodoAcademicoRepository.save(activo);
        if (periodoNuevoId != null) {
            mockMvc.perform(con(delete("/api/periodos-academicos/" + periodoNuevoId), admin));
        }
    }

    @Test
    void sinListaTodosLosDocentesEstanDisponibles() throws Exception {
        periodoNuevoId = periodoNuevo();

        assertEquals(idsDeDocentes("/api/docentes"), idsDeDocentes("/api/docentes/activos?periodoId=" + periodoNuevoId));
        mockMvc.perform(con(get("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(jsonPath("$.listaDocentesImportada").value(false));
    }

    @Test
    void marcarNoDisponibleSinListaDejaDisponiblesALosDemas() throws Exception {
        periodoNuevoId = periodoNuevo();
        String docente = docente("sinlista");
        Set<String> antes = idsDeDocentes("/api/docentes");

        marcar(admin, periodoNuevoId, docente, false).andExpect(status().isNoContent());

        Set<String> esperados = new HashSet<>(antes);
        esperados.remove(docente);
        assertEquals(esperados, idsDeDocentes("/api/docentes/activos?periodoId=" + periodoNuevoId));
        mockMvc.perform(con(get("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(jsonPath("$.listaDocentesImportada").value(true));
        mockMvc.perform(con(get("/api/docentes/" + docente), admin)).andExpect(status().isOk());

        marcar(admin, periodoNuevoId, docente, true).andExpect(status().isNoContent());
        assertEquals(antes, idsDeDocentes("/api/docentes/activos?periodoId=" + periodoNuevoId));
    }

    @Test
    void marcarDisponibleSinListaNoCambiaNada() throws Exception {
        periodoNuevoId = periodoNuevo();

        marcar(admin, periodoNuevoId, docente("disponible"), true).andExpect(status().isNoContent());

        mockMvc.perform(con(get("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(jsonPath("$.listaDocentesImportada").value(false));
    }

    @Test
    void unaClaseConDocenteNoDisponibleSeQuedaPeroNoSeExportaNiSeRepite() throws Exception {
        String docente = docente("sinsemestre");
        String materia = materia();
        String version = idVersionInicial();
        crearClase(version, materia, docente, "LUNES", 1).andExpect(status().isOk());

        marcar(admin, periodoActivoId, docente, false).andExpect(status().isNoContent());

        mockMvc.perform(con(get("/api/exportaciones/" + version + "/validacion"), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensajes[*].codigo", hasItem("DOCENTE_NO_DISPONIBLE")));
        crearClase(version, materia, docente, "MARTES", 2)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("DOCENTE_NO_DISPONIBLE"))
                .andExpect(jsonPath("$[0].mensaje", containsString("«Añadir profesor»")));

        marcar(admin, periodoActivoId, docente, true).andExpect(status().isNoContent());

        crearClase(version, materia, docente, "MARTES", 2).andExpect(status().isOk());
        mockMvc.perform(con(get("/api/exportaciones/" + version + "/validacion"), coordinador))
                .andExpect(jsonPath("$.mensajes[*].codigo", not(hasItem("DOCENTE_NO_DISPONIBLE"))));
    }

    @Test
    void unDocenteCreadoAManoQuedaDisponibleEnElPeriodoActivo() throws Exception {
        marcar(admin, periodoActivoId, docente("otro"), false).andExpect(status().isNoContent());

        String nuevo = docente("tardio");

        assertTrue(idsDeDocentes("/api/docentes/activos").contains(nuevo));
        assertTrue(idsDeDocentes("/api/docentes/activos?periodoId=" + periodoActivoId).contains(nuevo));
    }

    @Test
    void unDocenteQueYaExistePeroNoEstaEnLaListaNoSeDuplica() throws Exception {
        String existente = docente("fuera");
        String correo = correoDe(existente);
        marcar(admin, periodoActivoId, existente, false).andExpect(status().isNoContent());

        mockMvc.perform(con(post("/api/docentes"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Otro", correo.toUpperCase())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("DOCENTE_EXISTENTE"))
                .andExpect(jsonPath("$[0].docenteId").value(existente))
                .andExpect(jsonPath("$[0].disponible").value(false))
                .andExpect(jsonPath("$[0].mensaje", containsString("no está en la lista")));
        mockMvc.perform(con(get("/api/docentes/activos"), coordinador))
                .andExpect(jsonPath("$[?(@.id == '" + existente + "')]").isEmpty());

        mockMvc.perform(con(post("/api/docentes/" + existente + "/periodos/" + periodoActivoId), coordinador))
                .andExpect(status().isNoContent());

        assertTrue(idsDeDocentes("/api/docentes/activos").contains(existente));
        mockMvc.perform(con(post("/api/docentes"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Otro", correo)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("DOCENTE_EXISTENTE"))
                .andExpect(jsonPath("$[0].disponible").value(true))
                .andExpect(jsonPath("$[0].mensaje", containsString("ya está en")));
    }

    @Test
    void soloElAdministradorQuitaDocentesDelSemestre() throws Exception {
        String docente = docente("intocable");

        marcar(coordinador, periodoActivoId, docente, false).andExpect(status().isForbidden());
        marcar(sesionDecano(idFia()), periodoActivoId, docente, true).andExpect(status().isForbidden());
        assertTrue(idsDeDocentes("/api/docentes/activos").contains(docente));
    }

    @Test
    void borrarUnPeriodoConListaBorraSusFilasDeDisponibilidad() throws Exception {
        periodoNuevoId = periodoNuevo();
        marcar(admin, periodoNuevoId, docente("uno"), false).andExpect(status().isNoContent());
        assertTrue(!docentePeriodoRepository.idsDeDocentesDelPeriodo(UUID.fromString(periodoNuevoId)).isEmpty());

        mockMvc.perform(con(delete("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(status().isNoContent());

        assertTrue(docentePeriodoRepository.idsDeDocentesDelPeriodo(UUID.fromString(periodoNuevoId)).isEmpty());
        periodoNuevoId = null;
    }

    @Test
    void borrarUnDocenteBorraSusFilasDeDisponibilidad() throws Exception {
        String docente = docente("efimero");
        marcar(admin, periodoActivoId, docente("otro"), false).andExpect(status().isNoContent());
        assertTrue(docentePeriodoRepository.idsDeDocentesDelPeriodo(UUID.fromString(periodoActivoId))
                .contains(UUID.fromString(docente)));

        mockMvc.perform(con(delete("/api/docentes/" + docente), admin)).andExpect(status().isNoContent());

        assertTrue(!docentePeriodoRepository.idsDeDocentesDelPeriodo(UUID.fromString(periodoActivoId))
                .contains(UUID.fromString(docente)));
    }

    // --- ayudas ---

    private ResultActions marcar(String token, String periodo, String docente, boolean disponible) throws Exception {
        return mockMvc.perform(con(put("/api/periodos-academicos/" + periodo + "/docentes/" + docente), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"disponible\":" + disponible + "}"));
    }

    private String periodoNuevo() throws Exception {
        return JsonPath.read(mockMvc.perform(con(post("/api/periodos-academicos"), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":2093,\"semestre\":1,\"fechaInicio\":\"2093-03-01\",\"fechaFin\":\"2093-07-01\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private Set<String> idsDeDocentes(String ruta) throws Exception {
        List<String> ids = JsonPath.read(mockMvc.perform(con(get(ruta), admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$[*].id");
        return new HashSet<>(ids);
    }

    private String docente(String nombres) throws Exception {
        String correo = "periodo-" + UUID.randomUUID() + "@uam.edu.ni";
        return JsonPath.read(mockMvc.perform(con(post("/api/docentes"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(nombres, correo)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String correoDe(String docenteId) throws Exception {
        return JsonPath.read(mockMvc.perform(con(get("/api/docentes/" + docenteId), admin))
                .andReturn().getResponse().getContentAsString(), "$.correoInstitucional");
    }

    private static String json(String nombres, String correo) {
        return "{\"nombres\":\"" + nombres + "\",\"apellidos\":\"Del semestre\",\"correoInstitucional\":\"" + correo
                + "\",\"ultimoGradoAcad\":\"MAESTRIA\",\"estadoCivil\":\"SOLTERO\",\"sexo\":\"FEMENINO\"}";
    }

    private String materia() throws Exception {
        return JsonPath.read(mockMvc.perform(con(post("/api/materias"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"P" + UUID.randomUUID().toString().substring(0, 8)
                                + "\",\"nombre\":\"Materia del semestre\",\"horasSemanales\":2,"
                                + "\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\","
                                + "\"esIntocable\":false,\"nivelAcademico\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions crearClase(String version, String materia, String docente, String dia, int grupo) throws Exception {
        return mockMvc.perform(con(post("/api/clases-programadas"), coordinador)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materia + "\","
                        + "\"docenteId\":\"" + docente + "\",\"carreraIds\":[\"" + idCarrera("SIS", 1) + "\"],"
                        + "\"numeroGrupo\":" + grupo + ",\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\""
                        + dia + "\",\"horaInicio\":\"10:00\",\"horaFin\":\"12:00\"}]}"));
    }
}
