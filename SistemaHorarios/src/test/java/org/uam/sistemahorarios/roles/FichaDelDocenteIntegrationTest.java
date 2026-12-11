package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * La ficha del docente (#8 y #22): su color se guarda en el backend y sus bloqueos de
 * disponibilidad explican con quién y cuándo chocan.
 */
class FichaDelDocenteIntegrationTest extends PruebaConSesion {

    private String coordinador;
    private String docenteId;
    private String correo;
    private String materiaId;

    @BeforeEach
    void setUp() throws Exception {
        coordinador = sesionCoordinador("SIS");
        correo = "ficha-" + UUID.randomUUID() + "@uam.edu.ni";
        docenteId = JsonPath.read(mockMvc.perform(con(post("/api/docentes"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docente("Ficha")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
        materiaId = JsonPath.read(mockMvc.perform(con(post("/api/materias"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"F" + UUID.randomUUID().toString().substring(0, 8)
                                + "\",\"nombre\":\"Materia de la ficha\",\"horasSemanales\":2,"
                                + "\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\","
                                + "\"esIntocable\":false,\"nivelAcademico\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void elColorSeGuardaEnMayusculasYSeDevuelve() throws Exception {
        cambiarColor(coordinador, "{\"color\":\"#12ab34\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#12AB34"));

        mockMvc.perform(con(get("/api/docentes/" + docenteId), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#12AB34"));
        mockMvc.perform(con(get("/api/docentes"), sesionDecano(idFia())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + docenteId + "')].color").value("#12AB34"));
    }

    @Test
    void unColorInvalidoSeRechaza() throws Exception {
        cambiarColor(coordinador, "{\"color\":\"rojo\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]", containsString("#RRGGBB")));
    }

    @Test
    void conColorNuloVuelveAlCalculado() throws Exception {
        cambiarColor(coordinador, "{\"color\":\"#12ab34\"}").andExpect(status().isOk());

        cambiarColor(coordinador, "{\"color\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").doesNotExist());
        mockMvc.perform(con(get("/api/docentes/" + docenteId), coordinador))
                .andExpect(jsonPath("$.color").doesNotExist());
    }

    @Test
    void elDecanoNoCambiaElColor() throws Exception {
        cambiarColor(sesionDecano(idFia()), "{\"color\":\"#12ab34\"}").andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorTambienCambiaElColor() throws Exception {
        cambiarColor(tokenAdmin(), "{\"color\":\"#AA00BB\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#AA00BB"));
    }

    @Test
    void elPutCompletoDelDocenteNoBorraElColor() throws Exception {
        cambiarColor(coordinador, "{\"color\":\"#12ab34\"}").andExpect(status().isOk());

        mockMvc.perform(con(put("/api/docentes/" + docenteId), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docente("Editado")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombres").value("Editado"))
                .andExpect(jsonPath("$.color").value("#12AB34"));
        mockMvc.perform(con(get("/api/docentes/" + docenteId), coordinador))
                .andExpect(jsonPath("$.color").value("#12AB34"));
    }

    @Test
    void unaClaseQueChocaConUnBloqueoDiceQuienCuandoYPorQue() throws Exception {
        mockMvc.perform(con(post("/api/bloqueos-docente-externo"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"docenteId\":\"" + docenteId + "\",\"diaSemana\":\"LUNES\","
                                + "\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\","
                                + "\"carreraOrigen\":\"Ingeniería Industrial\"}"))
                .andExpect(status().isOk());
        String version = JsonPath.read(mockMvc.perform(con(post("/api/horario-versiones"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + idPeriodoActivo() + "\",\"carreraId\":\""
                                + idCarrera("SIS", 1) + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");

        mockMvc.perform(con(post("/api/clases-programadas"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(version, "LUNES", "09:00", "11:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("BLOQUEO_DOCENTE_EXTERNO"))
                .andExpect(jsonPath("$[0].mensaje", containsString(
                        "no está disponible el lunes de 08:00 a 10:00 (da clases en Ingeniería Industrial)")))
                .andExpect(jsonPath("$[0].mensaje", containsString("escribe la justificación de la excepción")));
        mockMvc.perform(con(post("/api/clases-programadas"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(version, "LUNES", "10:00", "12:00")))
                .andExpect(status().isOk());
    }

    @Test
    void unaExcepcionJustificadaSeGuardaYSeVeAlExportar() throws Exception {
        bloquear("MARTES", "08:00", "10:00");
        String version = nuevaVersion();
        String justificada = clase(version, 5, "MARTES", "09:00", "11:00", "El docente aceptó el cambio");

        String id = JsonPath.read(mockMvc.perform(con(post("/api/clases-programadas"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(justificada))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.justificacionBloqueo").value("El docente aceptó el cambio"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(con(put("/api/clases-programadas/" + id + "/validar"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(justificada))
                .andExpect(jsonPath("$.valido").value(true))
                .andExpect(jsonPath("$.mensajes[?(@.codigo == 'BLOQUEO_DOCENTE_EXTERNO')].severidad",
                        hasItem("ADVERTENCIA")))
                .andExpect(jsonPath("$.mensajes[?(@.codigo == 'BLOQUEO_DOCENTE_EXTERNO')].mensaje",
                        hasItem(containsString("Excepción justificada: El docente aceptó el cambio"))));
        mockMvc.perform(con(get("/api/exportaciones/" + version + "/validacion"), coordinador))
                .andExpect(jsonPath("$.mensajes[?(@.codigo == 'BLOQUEO_DOCENTE_EXTERNO')].mensaje",
                        hasItem(containsString("Justificación: El docente aceptó el cambio"))))
                .andExpect(jsonPath("$.mensajes[?(@.codigo == 'BLOQUEO_DOCENTE_EXTERNO')].severidad",
                        hasItem("ADVERTENCIA")));

        // Fuera del horario bloqueado, la justificación ya no aplica y se descarta.
        mockMvc.perform(con(put("/api/clases-programadas/" + id), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(version, 5, "MARTES", "10:00", "12:00", "El docente aceptó el cambio")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.justificacionBloqueo").value(nullValue()));

        // Un bloqueo nuevo sobre una clase ya armada impide exportar hasta justificarla.
        bloquear("MARTES", "11:00", "12:00");
        mockMvc.perform(con(get("/api/exportaciones/" + version + "/validacion"), coordinador))
                .andExpect(jsonPath("$.mensajes[?(@.codigo == 'BLOQUEO_DOCENTE_EXTERNO')].severidad",
                        hasItem("ERROR")))
                .andExpect(jsonPath("$.mensajes[?(@.codigo == 'BLOQUEO_DOCENTE_EXTERNO')].mensaje",
                        hasItem(containsString("Falta la justificación de la excepción."))));
    }

    private void bloquear(String dia, String inicio, String fin) throws Exception {
        mockMvc.perform(con(post("/api/bloqueos-docente-externo"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"docenteId\":\"" + docenteId + "\",\"diaSemana\":\"" + dia + "\","
                                + "\"horaInicio\":\"" + inicio + "\",\"horaFin\":\"" + fin + "\"}"))
                .andExpect(status().isOk());
    }

    private String nuevaVersion() throws Exception {
        return JsonPath.read(mockMvc.perform(con(post("/api/horario-versiones"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + idPeriodoActivo() + "\",\"carreraId\":\""
                                + idCarrera("SIS", 1) + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String clase(String version, String dia, String inicio, String fin) throws Exception {
        return clase(version, 1, dia, inicio, fin, null);
    }

    private String clase(String version, int grupo, String dia, String inicio, String fin, String justificacion)
            throws Exception {
        return "{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materiaId + "\","
                + "\"docenteId\":\"" + docenteId + "\",\"carreraIds\":[\"" + idCarrera("SIS", 1) + "\"],"
                + "\"numeroGrupo\":" + grupo + ",\"modalidadAsignada\":\"PRESENCIAL\","
                + (justificacion == null ? "" : "\"justificacionBloqueo\":\"" + justificacion + "\",")
                + "\"sesiones\":[{\"diaSemana\":\"" + dia + "\",\"horaInicio\":\"" + inicio
                + "\",\"horaFin\":\"" + fin + "\"}]}";
    }

    private ResultActions cambiarColor(String token, String json) throws Exception {
        return mockMvc.perform(con(put("/api/docentes/" + docenteId + "/color"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String docente(String nombres) {
        return "{\"nombres\":\"" + nombres + "\",\"apellidos\":\"Prueba\",\"correoInstitucional\":\"" + correo
                + "\",\"telefono\":\"5555-5555\",\"ultimoGradoAcad\":\"MAESTRIA\","
                + "\"estadoCivil\":\"SOLTERO\",\"domicilio\":\"Managua\",\"sexo\":\"FEMENINO\"}";
    }
}
