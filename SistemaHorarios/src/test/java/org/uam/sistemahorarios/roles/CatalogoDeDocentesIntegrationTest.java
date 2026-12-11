package org.uam.sistemahorarios.roles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CatalogoDeDocentesIntegrationTest extends PruebaConSesion {

    private String coordinadorSis;
    private String coordinadorInd;
    /** Da clases solo en Industrial. */
    private String deIndustrial;
    /** No da clases en ninguna carrera. */
    private String sinClases;

    @BeforeEach
    void setUp() throws Exception {
        coordinadorSis = sesionCoordinador("SIS");
        coordinadorInd = sesionCoordinador("IND");
        deIndustrial = crearDocente("Zeta");
        sinClases = crearDocente("Aaa");

        String materia = JsonPath.read(mockMvc.perform(con(post("/api/materias"), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"D" + System.nanoTime() % 1_000_000_000L + "\",\"nombre\":\"Procesos\","
                                + "\"horasSemanales\":2,\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\","
                                + "\"esIntocable\":false,\"nivelAcademico\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(con(post("/api/clases-programadas"), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horarioVersionId\":\"" + idVersionInicial("IND", 1) + "\",\"materiaId\":\"" + materia + "\","
                                + "\"docenteId\":\"" + deIndustrial + "\",\"carreraIds\":[\"" + idCarrera("IND", 1) + "\"],"
                                + "\"numeroGrupo\":1,\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"SABADO\","
                                + "\"horaInicio\":\"13:00\",\"horaFin\":\"15:00\"}]}"))
                .andExpect(status().isOk());
    }

    @Test
    void laListaDeUnaCarreraEmpiezaPorQuienesYaDieronClaseEnElla() throws Exception {
        String lista = mockMvc.perform(con(get("/api/docentes"), coordinadorInd))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(lista, "$[*].id");
        assertThat(ids.indexOf(deIndustrial)).isLessThan(ids.indexOf(sinClases));
    }

    @Test
    void losDatosPersonalesSoloLosVeQuienTieneAlDocente() throws Exception {
        mockMvc.perform(con(get("/api/docentes/" + deIndustrial), coordinadorSis))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombres").value("Zeta"))
                .andExpect(jsonPath("$.ultimoGradoAcad").value("MAESTRIA"))
                .andExpect(jsonPath("$.domicilio").doesNotExist())
                .andExpect(jsonPath("$.telefono").doesNotExist());
        mockMvc.perform(con(get("/api/docentes/" + deIndustrial), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domicilio").value("Managua"));
        mockMvc.perform(con(get("/api/docentes/" + deIndustrial), sesionDecano(idFia())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domicilio").value("Managua"));
    }

    @Test
    void elCoordinadorNoEditaDocentesDeOtraCarrera() throws Exception {
        mockMvc.perform(con(put("/api/docentes/" + deIndustrial), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docente("Zeta", "otro-" + System.nanoTime())))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(put("/api/docentes/" + sinClases), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docente("Aaa", "otro-" + System.nanoTime())))
                .andExpect(status().isOk());
    }

    private String crearDocente(String nombres) throws Exception {
        return JsonPath.read(mockMvc.perform(con(post("/api/docentes"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docente(nombres, "docente-" + System.nanoTime())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static String docente(String nombres, String usuarioCorreo) {
        return "{\"nombres\":\"" + nombres + "\",\"apellidos\":\"Prueba\",\"correoInstitucional\":\"" + usuarioCorreo
                + "@uam.edu.ni\",\"telefono\":\"5555-5555\",\"ultimoGradoAcad\":\"MAESTRIA\","
                + "\"estadoCivil\":\"SOLTERO\",\"domicilio\":\"Managua\",\"sexo\":\"FEMENINO\"}";
    }
}
