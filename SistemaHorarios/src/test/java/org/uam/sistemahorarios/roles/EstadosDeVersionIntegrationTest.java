package org.uam.sistemahorarios.roles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.uam.sistemahorarios.repository.SesionClaseRepository;

/**
 * Los estados de una versión avanzan en orden y solo el borrador se edita o se borra (#2 y #9).
 * Cada prueba usa versiones nuevas: la versión inicial la comparten las demás pruebas.
 */
class EstadosDeVersionIntegrationTest extends PruebaConSesion {

    @Autowired
    private SesionClaseRepository sesionClaseRepository;

    private String coordinador;
    private String periodoId;
    private String sis;
    private String materiaId;
    private String docenteId;
    private String version;

    @BeforeEach
    void setUp() throws Exception {
        coordinador = sesionCoordinador("SIS");
        sis = idCarrera("SIS", 1);
        periodoId = idPeriodoActivo();
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        materiaId = idDe(mockMvc.perform(con(post("/api/materias"), coordinador)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"E" + sufijo + "\",\"nombre\":\"Materia de estados\",\"horasSemanales\":2,"
                        + "\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\",\"esIntocable\":false,"
                        + "\"nivelAcademico\":1}")));
        docenteId = idDe(mockMvc.perform(con(post("/api/docentes"), coordinador)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombres\":\"Estados\",\"apellidos\":\"Prueba\",\"correoInstitucional\":\"estados-" + sufijo
                        + "@uam.edu.ni\",\"telefono\":\"5555-5555\",\"ultimoGradoAcad\":\"MAESTRIA\","
                        + "\"estadoCivil\":\"SOLTERO\",\"domicilio\":\"Managua\",\"sexo\":\"FEMENINO\"}")));
        version = nuevaVersion();
    }

    @Test
    void unBorradorSeCierraYSeReabre() throws Exception {
        cambiarEstado(version, "EN_REVISION")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_REVISION"))
                .andExpect(jsonPath("$.editable").value(false))
                .andExpect(jsonPath("$.estadosSiguientes[0]").value("BORRADOR"));
        cambiarEstado(version, "BORRADOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.editable").value(true));
        mockMvc.perform(con(post("/api/horario-versiones/" + version + "/cerrar"), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_REVISION"));
    }

    @Test
    void lasObservacionesSeAnotanAunqueLaVersionEsteCerrada() throws Exception {
        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());
        // Lo mismo que envía el panel de versiones: sin estado, que solo cambia con /estado.
        mockMvc.perform(con(put("/api/horario-versiones/" + version), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"observaciones\":\"Revisada con Sala Docente\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_REVISION"))
                .andExpect(jsonPath("$.observaciones").value("Revisada con Sala Docente"));
    }

    @Test
    void losEstadosNoSeSaltan() throws Exception {
        cambiarEstado(version, "APROBADA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("TRANSICION_INVALIDA"));
        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());
        cambiarEstado(version, "EXPORTADA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].mensaje", containsString("descargar su Excel")));
        mockMvc.perform(con(put("/api/horario-versiones/" + version), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"estado\":\"APROBADA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("TRANSICION_INVALIDA"));
    }

    @Test
    void unaVersionNuevaEmpiezaEnBorrador() throws Exception {
        mockMvc.perform(con(post("/api/horario-versiones"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"carreraId\":\"" + sis
                                + "\",\"estado\":\"APROBADA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("TRANSICION_INVALIDA"));
    }

    @Test
    void soloElBorradorAdmiteCambiosEnSusClases() throws Exception {
        String clase = idDe(crearClase(coordinador, version, sis, "LUNES"));
        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());

        crearClase(coordinador, version, sis, "MARTES")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_NO_EDITABLE"))
                .andExpect(jsonPath("$[0].mensaje", containsString("Reábrela")));
        mockMvc.perform(con(put("/api/clases-programadas/" + clase), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(version, sis, "MIERCOLES")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_NO_EDITABLE"));
        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinador))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_NO_EDITABLE"));
        mockMvc.perform(con(post("/api/clases-programadas/validar"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(version, sis, "JUEVES")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valido").value(false))
                .andExpect(jsonPath("$.mensajes[0].codigo").value("VERSION_NO_EDITABLE"));

        cambiarEstado(version, "BORRADOR").andExpect(status().isOk());
        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinador))
                .andExpect(status().isNoContent());
    }

    @Test
    void alExportarLaVersionQuedaExportadaYDespuesSoloSeApruebaOSeRechaza() throws Exception {
        String clase = idDe(crearClase(coordinador, version, sis, "LUNES"));
        exportar()
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_EN_BORRADOR"));

        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());
        exportar().andExpect(status().isOk());
        mockMvc.perform(con(get("/api/horario-versiones/" + version), coordinador))
                .andExpect(jsonPath("$.estado").value("EXPORTADA"))
                .andExpect(jsonPath("$.estadosSiguientes.length()").value(2));
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinador))
                .andExpect(jsonPath("$.estado").value("ENVIADO"));

        cambiarEstado(version, "BORRADOR").andExpect(status().isConflict());
        cambiarEstado(version, "RECHAZADA").andExpect(status().isOk());
        // Una versión rechazada ya no se reabre: solo queda crear una nueva.
        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinador))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].mensaje", not(containsString("Reábrela"))));
        cambiarEstado(version, "APROBADA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].mensaje", containsString("crea una versión nueva")));
        exportar()
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_FINALIZADA"));
    }

    @Test
    void soloSeImportaLaRevisionDeUnaVersionExportada() throws Exception {
        String clase = idDe(crearClase(coordinador, version, sis, "LUNES"));
        importarRevision(clase, "APROBADO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("REVISION_FUERA_DE_TIEMPO"));

        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());
        exportar().andExpect(status().isOk());
        importarRevision(clase, "APROBADO").andExpect(status().isNoContent());
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinador))
                .andExpect(jsonPath("$.estado").value("APROBADO"));
    }

    @Test
    void laCopiaDeUnaVersionCerradaEsUnBorrador() throws Exception {
        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());
        mockMvc.perform(con(post("/api/horario-versiones/" + version + "/duplicar"), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BORRADOR"))
                .andExpect(jsonPath("$.editable").value(true));
    }

    @Test
    void seBorraUnBorradorConSusClases() throws Exception {
        String clase = idDe(crearClase(coordinador, version, sis, "LUNES"));
        UUID claseId = UUID.fromString(clase);
        assertThat(sesionClaseRepository.findByClaseProgramadaId(claseId)).hasSize(1);
        int numero = JsonPath.read(mockMvc.perform(con(get("/api/horario-versiones/" + version), coordinador))
                .andReturn().getResponse().getContentAsString(), "$.numeroVersion");

        mockMvc.perform(con(delete("/api/horario-versiones/" + version), coordinador))
                .andExpect(status().isNoContent());

        mockMvc.perform(con(get("/api/horario-versiones/" + version), coordinador)).andExpect(status().isNotFound());
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinador)).andExpect(status().isNotFound());
        assertThat(sesionClaseRepository.findByClaseProgramadaId(claseId)).isEmpty();
        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", idVersionInicial()), tokenAdmin()))
                .andExpect(status().isOk());
        mockMvc.perform(con(get("/api/horario-versiones"), tokenAdmin())).andExpect(status().isOk());
        // El número de la versión borrada no se reutiliza (la restricción única lo sigue incluyendo).
        mockMvc.perform(con(get("/api/horario-versiones/" + nuevaVersion()), coordinador))
                .andExpect(jsonPath("$.numeroVersion", greaterThan(numero)));
    }

    @Test
    void noSeBorraUnaVersionQueNoEsBorrador() throws Exception {
        cambiarEstado(version, "EN_REVISION").andExpect(status().isOk());

        mockMvc.perform(con(delete("/api/horario-versiones/" + version), coordinador))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_NO_BORRABLE"));
    }

    @Test
    void noSeBorraLaUnicaVersionDeUnPeriodo() throws Exception {
        String periodo = idDe(mockMvc.perform(con(post("/api/periodos-academicos"), tokenAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"anio\":2001,\"semestre\":1,"
                        + "\"fechaInicio\":\"2001-01-08\",\"fechaFin\":\"2001-06-30\"}")));
        // El período crea solo la versión 1 de cada carrera-semestre.
        String versiones = mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", periodo)
                        .param("carreraId", sis), coordinador))
                .andReturn().getResponse().getContentAsString();
        String unica = JsonPath.read(versiones, "$[0].id");

        mockMvc.perform(con(delete("/api/horario-versiones/" + unica), coordinador))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("UNICA_VERSION"));
    }

    @Test
    void noSeBorraUnaVersionConClasesQueNoPuedeEditar() throws Exception {
        // Una clase compartida solo la edita quien la creó: aquí, otro coordinador de Sistemas.
        String otro = sesionCoordinador("SIS");
        mockMvc.perform(con(post("/api/clases-programadas"), otro)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(version, sis, "VIERNES")
                                .replace("\"" + sis + "\"]", "\"" + sis + "\",\"" + idCarrera("IND", 1) + "\"]")))
                .andExpect(status().isOk());

        mockMvc.perform(con(delete("/api/horario-versiones/" + version), coordinador))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("VERSION_CON_CLASES_AJENAS"));
    }

    private String nuevaVersion() throws Exception {
        return idDe(mockMvc.perform(con(post("/api/horario-versiones"), coordinador)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"carreraId\":\"" + sis
                        + "\",\"observaciones\":\"Prueba de estados\"}")));
    }

    private ResultActions cambiarEstado(String id, String estado) throws Exception {
        return mockMvc.perform(con(post("/api/horario-versiones/" + id + "/estado"), coordinador)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"" + estado + "\"}"));
    }

    private ResultActions exportar() throws Exception {
        return mockMvc.perform(con(get("/api/exportaciones/" + version + "/archivo"), coordinador));
    }

    /** Un Excel como el que devuelve Sala Docente: desde la cuarta fila, la columna U trae la revisión y la V la clase. */
    private ResultActions importarRevision(String claseId, String revision) throws Exception {
        ByteArrayOutputStream contenido = new ByteArrayOutputStream();
        try (Workbook libro = new XSSFWorkbook()) {
            Row fila = libro.createSheet().createRow(3);
            fila.createCell(20).setCellValue(revision);
            fila.createCell(21).setCellValue(claseId);
            libro.write(contenido);
        }
        MockMultipartFile archivo = new MockMultipartFile("archivo", "revision.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", contenido.toByteArray());
        // En Spring 7 el builder multipart ya no es un MockHttpServletRequestBuilder: la sesión va a mano.
        return mockMvc.perform(multipart("/api/exportaciones/importar-revision").file(archivo)
                .header("Authorization", "Bearer " + coordinador));
    }

    private ResultActions crearClase(String token, String versionId, String carrera, String dia) throws Exception {
        return mockMvc.perform(con(post("/api/clases-programadas"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(clase(versionId, carrera, dia)));
    }

    private String clase(String versionId, String carrera, String dia) {
        return "{\"horarioVersionId\":\"" + versionId + "\",\"materiaId\":\"" + materiaId + "\","
                + "\"docenteId\":\"" + docenteId + "\",\"carreraIds\":[\"" + carrera + "\"],\"numeroGrupo\":1,"
                + "\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[{\"diaSemana\":\"" + dia + "\","
                + "\"horaInicio\":\"08:00\",\"horaFin\":\"10:00\"}]}";
    }

    private String idDe(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
    }
}
