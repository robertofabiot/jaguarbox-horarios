package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Un solo período académico (#3): lo administra el administrador, lleva año y semestre, nace con la
 * versión 1 de cada carrera-semestre y el activo lo elige el administrador. Usa los años 2090 a 2099 para no chocar con otros datos.
 */
class PeriodoAcademicoIntegrationTest extends PruebaConSesion {

    @Test
    void elAdministradorCreaUnPeriodoYNaceConLaVersionUnoDeCadaCarrera() throws Exception {
        String admin = tokenAdmin();

        String periodo = crear(admin, 2090, 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Semestre II - 2090"))
                .andExpect(jsonPath("$.anio").value(2090))
                .andExpect(jsonPath("$.semestre").value(2))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(periodo, "$.id");

        List<String> carreras = JsonPath.read(mockMvc.perform(con(get("/api/carreras"), admin))
                .andReturn().getResponse().getContentAsString(), "$[*].id");
        mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", id), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(carreras.size()))
                .andExpect(jsonPath("$[*].numeroVersion", everyItem(is(1))))
                .andExpect(jsonPath("$[*].estado", everyItem(is("BORRADOR"))))
                .andExpect(jsonPath("$[*].carrera.id", containsInAnyOrder(carreras.toArray())));
    }

    @Test
    void noSeRepiteUnPeriodo() throws Exception {
        String admin = tokenAdmin();
        crear(admin, 2091, 1).andExpect(status().isOk());

        crear(admin, 2091, 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("PERIODO_DUPLICADO"))
                .andExpect(jsonPath("$[0].mensaje", containsString("Semestre I - 2091")));
    }

    @Test
    void soloElAdministradorCreaPeriodosPeroTodosLosLeen() throws Exception {
        crear(sesionCoordinador("SIS"), 2092, 1).andExpect(status().isForbidden());
        mockMvc.perform(con(get("/api/periodos-academicos"), sesionDecano(idFia())))
                .andExpect(status().isOk());
        mockMvc.perform(con(get("/api/periodos-academicos/activo"), sesionCoordinador("IND")))
                .andExpect(status().isOk());
    }

    @Test
    void lasFechasDebenIrEnOrden() throws Exception {
        mockMvc.perform(con(post("/api/periodos-academicos"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":2093,\"semestre\":1,\"fechaInicio\":\"2093-07-01\",\"fechaFin\":\"2093-03-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("La fecha de inicio no puede ser posterior a la de fin."));
    }

    @Test
    void unPeriodoSoloCambiaDeFechas() throws Exception {
        String admin = tokenAdmin();
        String id = JsonPath.read(crear(admin, 2094, 1).andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(con(put("/api/periodos-academicos/" + id), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":2095,\"semestre\":1,\"fechaInicio\":\"2094-03-01\",\"fechaFin\":\"2094-07-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("El año y el semestre de un período no cambian."));
        mockMvc.perform(con(put("/api/periodos-academicos/" + id), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":2094,\"semestre\":1,\"fechaInicio\":\"2094-03-15\",\"fechaFin\":\"2094-07-15\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fechaInicio").value("2094-03-15"))
                .andExpect(jsonPath("$.nombre").value("Semestre I - 2094"));
    }

    @Test
    void elAdministradorEligeElPeriodoActivo() throws Exception {
        String admin = tokenAdmin();
        String original = idPeriodoActivo();
        String id = JsonPath.read(crear(admin, 2096, 2).andReturn().getResponse().getContentAsString(), "$.id");
        try {
            mockMvc.perform(con(put("/api/configuracion/periodo-activo"), sesionCoordinador("SIS"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"periodoAcademicoId\":\"" + id + "\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(con(put("/api/configuracion/periodo-activo"), admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"periodoAcademicoId\":\"" + id + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.periodoActivo.id").value(id));
            mockMvc.perform(con(get("/api/periodos-academicos/activo"), admin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id));
        } finally {
            mockMvc.perform(con(put("/api/configuracion/periodo-activo"), admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"periodoAcademicoId\":\"" + original + "\"}"))
                    .andExpect(status().isOk());
        }
        org.assertj.core.api.Assertions.assertThat(idPeriodoActivo()).isEqualTo(original);
    }

    @Test
    void noSeBorraElPeriodoActivoNiUnoConVersiones() throws Exception {
        String admin = tokenAdmin();
        mockMvc.perform(con(delete("/api/periodos-academicos/" + idPeriodoActivo()), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("PERIODO_ACTIVO"));

        String id = JsonPath.read(crear(admin, 2097, 1).andReturn().getResponse().getContentAsString(), "$.id");
        // Con una versión 2 el período ya tiene trabajo.
        mockMvc.perform(con(post("/api/horario-versiones/" + versionUno(id, "SIS") + "/duplicar"),
                        sesionCoordinador("SIS")))
                .andExpect(status().isOk());
        mockMvc.perform(con(delete("/api/periodos-academicos/" + id), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("PERIODO_CON_VERSIONES"))
                .andExpect(jsonPath("$[0].mensaje").value("Semestre I - 2097 ya tiene trabajo en los horarios de "
                        + "Ingeniería en Sistemas (semestre 1). Solo se borra un período cuyas versiones 1 están vacías."));
    }

    @Test
    void unPeriodoVacioSeBorraConSusVersionesYSePuedeVolverACrear() throws Exception {
        String admin = tokenAdmin();
        String id = JsonPath.read(crear(admin, 2098, 1).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(con(delete("/api/periodos-academicos/" + id), sesionCoordinador("SIS")))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(delete("/api/periodos-academicos/" + id), admin))
                .andExpect(status().isNoContent());
        mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", id), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        String otraVez = JsonPath.read(crear(admin, 2098, 1).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(con(delete("/api/periodos-academicos/" + otraVez), admin))
                .andExpect(status().isNoContent());
    }

    @Test
    void unPeriodoConClasesOExportacionesNoSeBorraYDiceEnQueCarreras() throws Exception {
        String admin = tokenAdmin();
        String id = JsonPath.read(crear(admin, 2099, 1).andReturn().getResponse().getContentAsString(), "$.id");
        String coordinadorSis = sesionCoordinador("SIS");
        String sufijo = java.util.UUID.randomUUID().toString().substring(0, 8);
        String materia = JsonPath.read(mockMvc.perform(con(post("/api/materias"), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"P" + sufijo + "\",\"nombre\":\"Materia del período\",\"horasSemanales\":2,"
                                + "\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\",\"esIntocable\":false,"
                                + "\"nivelAcademico\":1}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(con(post("/api/clases-programadas"), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horarioVersionId\":\"" + versionUno(id, "SIS") + "\",\"materiaId\":\"" + materia + "\","
                                + "\"carreraIds\":[\"" + idCarrera("SIS", 1) + "\"],\"numeroGrupo\":1,"
                                + "\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"LUNES\","
                                + "\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\"}]}"))
                .andExpect(status().isOk());
        mockMvc.perform(con(post("/api/exportaciones"), sesionCoordinador("IND"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horarioVersionId\":\"" + versionUno(id, "IND") + "\",\"nombreArchivo\":\"ind.xlsx\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(con(delete("/api/periodos-academicos/" + id), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("PERIODO_CON_VERSIONES"))
                .andExpect(jsonPath("$[0].mensaje").value("Semestre I - 2099 ya tiene trabajo en los horarios de "
                        + "Ingeniería Industrial (semestre 1) y Ingeniería en Sistemas (semestre 1). "
                        + "Solo se borra un período cuyas versiones 1 están vacías."));
    }

    @Test
    void elCoordinadorCambiaLosDiasDeAlertaSinTocarElPeriodoActivo() throws Exception {
        String activo = idPeriodoActivo();

        mockMvc.perform(con(put("/api/configuracion"), sesionCoordinador("SIS"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diasAlertaEnviado\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasAlertaEnviado").value(5))
                .andExpect(jsonPath("$.periodoActivo.id").value(activo));
        org.assertj.core.api.Assertions.assertThat(idPeriodoActivo()).isEqualTo(activo);
        // Deja el valor sembrado.
        mockMvc.perform(con(put("/api/configuracion"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"diasAlertaEnviado\":3}"))
                .andExpect(status().isOk());
    }

    private String versionUno(String periodoId, String codigo) throws Exception {
        String versiones = mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", periodoId)
                        .param("carreraId", idCarrera(codigo, 1)), tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(versiones, "$[0].id");
    }

    private ResultActions crear(String token, int anio, int semestre) throws Exception {
        return mockMvc.perform(con(post("/api/periodos-academicos"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"anio\":" + anio + ",\"semestre\":" + semestre
                        + ",\"fechaInicio\":\"" + anio + "-03-01\",\"fechaFin\":\"" + anio + "-07-01\"}"));
    }
}
