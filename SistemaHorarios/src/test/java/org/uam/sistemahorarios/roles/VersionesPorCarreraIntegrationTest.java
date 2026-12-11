package org.uam.sistemahorarios.roles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.uam.sistemahorarios.repository.ExportacionRepository;

/**
 * Cada carrera-semestre tiene sus propias versiones, y una clase compartida vive solo en la versión
 * de su carrera dueña (#15). Cada prueba trabaja en versiones nuevas, que son las vigentes, y las
 * borra al terminar.
 */
class VersionesPorCarreraIntegrationTest extends PruebaConSesion {

    private record Creada(String id, String token) {
    }

    @Autowired
    private ExportacionRepository exportacionRepository;

    private final Deque<Creada> versionesCreadas = new ArrayDeque<>();
    private String coordinadorSis;
    private String coordinadorInd;
    private String sis;
    private String ind;
    private String periodoId;

    @BeforeEach
    void setUp() throws Exception {
        coordinadorSis = sesionCoordinador("SIS");
        coordinadorInd = sesionCoordinador("IND");
        sis = idCarrera("SIS", 1);
        ind = idCarrera("IND", 1);
        periodoId = idPeriodoActivo();
    }

    @AfterEach
    void borrarLasVersionesCreadas() throws Exception {
        while (!versionesCreadas.isEmpty()) {
            Creada version = versionesCreadas.pop();
            mockMvc.perform(con(delete("/api/horario-versiones/" + version.id()), version.token()))
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void cadaCarreraTieneSuVersionUno() throws Exception {
        String deSistemas = idVersionInicial("SIS", 1);
        String deIndustrial = idVersionInicial("IND", 1);

        assertThat(deSistemas).isNotEqualTo(deIndustrial);
        mockMvc.perform(con(get("/api/horario-versiones/" + deSistemas), coordinadorSis))
                .andExpect(jsonPath("$.numeroVersion").value(1))
                .andExpect(jsonPath("$.carrera.id").value(sis));
        mockMvc.perform(con(get("/api/horario-versiones/" + deIndustrial), coordinadorInd))
                .andExpect(jsonPath("$.numeroVersion").value(1))
                .andExpect(jsonPath("$.carrera.id").value(ind));
    }

    @Test
    void cadaCarreraNumeraSusVersionesPorSuCuenta() throws Exception {
        String base = nuevaVersion(coordinadorSis, sis);
        int numero = numeroDe(base);
        nuevaVersion(coordinadorInd, ind);
        nuevaVersion(coordinadorInd, ind);

        String copia = duplicar(coordinadorSis, base);

        mockMvc.perform(con(get("/api/horario-versiones/" + copia), coordinadorSis))
                .andExpect(jsonPath("$.carrera.id").value(sis))
                .andExpect(jsonPath("$.numeroVersion").value(numero + 1));
    }

    @Test
    void soloElCoordinadorDeLaCarreraTocaSusVersiones() throws Exception {
        String version = nuevaVersion(coordinadorSis, sis);

        mockMvc.perform(con(post("/api/horario-versiones/" + version + "/cerrar"), coordinadorInd))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(post("/api/horario-versiones/" + version + "/duplicar"), coordinadorInd))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(post("/api/horario-versiones/" + version + "/estado"), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_REVISION\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(put("/api/horario-versiones/" + version), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"observaciones\":\"Ajena\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(delete("/api/horario-versiones/" + version), coordinadorInd))
                .andExpect(status().isForbidden());
        crearVersion(coordinadorInd, sis)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detalles[0]", containsString("Ingeniería en Sistemas")));
    }

    @Test
    void unaVersionNecesitaCarreraYNoLaCambia() throws Exception {
        mockMvc.perform(con(post("/api/horario-versiones"), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("Indica la carrera-semestre de la versión."));

        String version = nuevaVersion(coordinadorSis, sis);
        mockMvc.perform(con(put("/api/horario-versiones/" + version), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"carreraId\":\"" + ind + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("Una versión no cambia de carrera."));
    }

    @Test
    void elListadoDeVersionesRespetaLaCarreraYLoQueVeCadaUno() throws Exception {
        mockMvc.perform(con(get("/api/horario-versiones").param("carreraId", sis), coordinadorSis))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].carrera.id", hasItem(sis)))
                .andExpect(jsonPath("$[*].carrera.id", everyItem(org.hamcrest.Matchers.is(sis))));
        mockMvc.perform(con(get("/api/horario-versiones"), coordinadorSis))
                .andExpect(jsonPath("$[*].carrera.codigo", not(hasItem("IND"))));
        mockMvc.perform(con(get("/api/horario-versiones").param("carreraId", ind), coordinadorSis))
                .andExpect(status().isForbidden());

        String decano = sesionDecano(idFia());
        mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", periodoId), decano))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].carrera.id", hasItem(sis)))
                .andExpect(jsonPath("$[*].carrera.id", hasItem(ind)));
    }

    @Test
    void unaCarreraNuevaNaceConSuVersionUnoYAlBorrarlaSeVa() throws Exception {
        String carrera = crearSemestreDeSistemas(9);
        try {
            mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", periodoId)
                            .param("carreraId", carrera), coordinadorSis))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].numeroVersion").value(1))
                    .andExpect(jsonPath("$[0].estado").value("BORRADOR"));
        } finally {
            mockMvc.perform(con(delete("/api/carreras/" + carrera), tokenAdmin()))
                    .andExpect(status().isNoContent());
        }

        mockMvc.perform(con(get("/api/horario-versiones").param("periodoId", periodoId), tokenAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.carrera.id == '" + carrera + "')]", empty()));
    }

    @Test
    void unaCarreraConVersionesExportadasNoSeBorra() throws Exception {
        String carrera = crearSemestreDeSistemas(8);
        String version = JsonPath.read(mockMvc.perform(con(get("/api/horario-versiones")
                        .param("carreraId", carrera), coordinadorSis))
                .andReturn().getResponse().getContentAsString(), "$[0].id");
        String exportacion = idDe(mockMvc.perform(con(post("/api/exportaciones"), coordinadorSis)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"horarioVersionId\":\"" + version + "\",\"nombreArchivo\":\"prueba.xlsx\"}")));
        try {
            mockMvc.perform(con(delete("/api/carreras/" + carrera), tokenAdmin()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$[0].codigo").value("CARRERA_CON_EXPORTACIONES"))
                    .andExpect(jsonPath("$[0].mensaje").value(
                            "Ingeniería en Sistemas (semestre 8) tiene versiones exportadas y no se puede borrar."));
        } finally {
            exportacionRepository.deleteById(UUID.fromString(exportacion));
            mockMvc.perform(con(delete("/api/carreras/" + carrera), tokenAdmin()))
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    void crearUnaCarreraNoSobrescribeLaDeOtraCoordinacion() throws Exception {
        String creada = idDe(mockMvc.perform(con(post("/api/carreras"), coordinadorSis)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":\"" + ind + "\",\"codigo\":\"SIS\",\"semestre\":7,"
                        + "\"nombre\":\"Ingeniería en Sistemas\"}")));

        assertThat(creada).isNotEqualTo(ind);
        mockMvc.perform(con(get("/api/carreras/" + ind), coordinadorInd))
                .andExpect(jsonPath("$.codigo").value("IND"))
                .andExpect(jsonPath("$.semestre").value(1));
        mockMvc.perform(con(delete("/api/carreras/" + creada), tokenAdmin()))
                .andExpect(status().isNoContent());
    }

    @Test
    void soloElCoordinadorDeLaCarreraRegistraSusExportaciones() throws Exception {
        String version = nuevaVersion(coordinadorSis, sis);

        mockMvc.perform(con(post("/api/exportaciones"), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"horarioVersionId\":\"" + version + "\",\"nombreArchivo\":\"ajena.xlsx\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaClaseCompartidaSeVeEnVivoYEnSoloLecturaEnLaOtraCarrera() throws Exception {
        String deSistemas = nuevaVersion(coordinadorSis, sis);
        String deIndustrial = nuevaVersion(coordinadorInd, ind);
        String materia = crearMateria();
        String contenido = clase(deSistemas, materia, null, 1, lunes(), sis, ind);
        String compartida = idDe(crearClase(coordinadorSis, contenido));

        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", deIndustrial), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + compartida + "')].horarioVersion.carrera.codigo",
                        contains("SIS")));
        // También desde una versión vieja de Industrial: siempre se ve como está hoy en la dueña.
        mockMvc.perform(con(get("/api/clases-programadas")
                        .param("horarioVersionId", idVersionInicial("IND", 1)), coordinadorInd))
                .andExpect(jsonPath("$[?(@.id == '" + compartida + "')]").isNotEmpty());
        mockMvc.perform(con(put("/api/clases-programadas/" + compartida), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contenido))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(delete("/api/clases-programadas/" + compartida), coordinadorInd))
                .andExpect(status().isForbidden());

        String copia = duplicar(coordinadorSis, deSistemas);

        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", deIndustrial), coordinadorInd))
                .andExpect(jsonPath("$[?(@.materia.id == '" + materia + "')].horarioVersion.id", contains(copia)));
    }

    @Test
    void unaClaseCompartidaSeSigueEditandoEnUnBorradorViejo() throws Exception {
        String vieja = nuevaVersion(coordinadorSis, sis);
        nuevaVersion(coordinadorInd, ind);
        String materia = crearMateria();
        String compartida = idDe(crearClase(coordinadorSis, clase(vieja, materia, null, 1, lunes(), sis, ind)));
        duplicar(coordinadorSis, vieja);

        // La copia de la versión nueva es la misma clase, no un duplicado de la que se edita.
        mockMvc.perform(con(put("/api/clases-programadas/" + compartida), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(vieja, materia, null, 1, sesion("MIERCOLES", "08:00", "10:00"), sis, ind)))
                .andExpect(status().isOk());
    }

    @Test
    void laClaseIncluyeLaCarreraDeSuVersionYNoCambiaDeVersion() throws Exception {
        String deSistemas = nuevaVersion(coordinadorSis, sis);
        String otra = nuevaVersion(coordinadorSis, sis);
        String materia = crearMateria();

        crearClase(coordinadorSis, clase(deSistemas, materia, null, 1, lunes(), ind))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value(
                        "La clase debe incluir Ingeniería en Sistemas (semestre 1), que es la carrera de su versión."));
        crearClase(coordinadorInd, clase(deSistemas, materia, null, 1, lunes(), ind))
                .andExpect(status().isForbidden());

        String creada = idDe(crearClase(coordinadorSis, clase(deSistemas, materia, null, 1, lunes(), sis)));
        mockMvc.perform(con(put("/api/clases-programadas/" + creada), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(otra, materia, null, 1, lunes(), sis)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("Una clase no cambia de versión."));
        mockMvc.perform(con(put("/api/clases-programadas/" + creada), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(deSistemas, materia, null, 1, lunes(), ind)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void noHayDosClasesConLaMismaMateriaYGrupoEnLoQueVeUnaCarrera() throws Exception {
        String deSistemas = nuevaVersion(coordinadorSis, sis);
        String deIndustrial = nuevaVersion(coordinadorInd, ind);
        String materia = crearMateria();
        String compartida = idDe(crearClase(coordinadorSis, clase(deSistemas, materia, null, 1, lunes(), sis, ind)));
        String martes = sesion("MARTES", "08:00", "10:00");

        crearClase(coordinadorInd, clase(deIndustrial, materia, null, 1, martes, ind))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[?(@.codigo=='MATERIA_GRUPO_DUPLICADO')].mensaje", contains(
                        "Ya existe " + nombreDe(materia) + " grupo 1 en el horario de Ingeniería Industrial (semestre 1)."
                                + " Agrega las sesiones a esa clase en lugar de crear otra.")));
        crearClase(coordinadorSis, clase(deSistemas, materia, null, 1, martes, sis))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[?(@.codigo=='MATERIA_GRUPO_DUPLICADO')]").isNotEmpty());
        crearClase(coordinadorInd, clase(deIndustrial, materia, null, 2, martes, ind))
                .andExpect(status().isOk());
        // La propia clase no cuenta como duplicado al editarla.
        mockMvc.perform(con(put("/api/clases-programadas/" + compartida), coordinadorSis)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(clase(deSistemas, materia, null, 1, lunes(), sis, ind)))
                .andExpect(status().isOk());
    }

    @Test
    void lasSesionesDeUnaClaseNoSeCruzan() throws Exception {
        String version = nuevaVersion(coordinadorSis, sis);
        String sesiones = sesion("MARTES", "08:00", "10:00") + "," + sesion("MARTES", "09:00", "11:00");

        crearClase(coordinadorSis, clase(version, crearMateria(), null, 1, sesiones, sis))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[?(@.codigo=='SESIONES_SE_CRUZAN')].mensaje", contains(
                        "Las sesiones de la clase se cruzan entre sí: martes de 08:00 a 10:00 y de 09:00 a 11:00.")));
    }

    @Test
    void unDocenteNoChocaEntreCarreras() throws Exception {
        String deSistemas = nuevaVersion(coordinadorSis, sis);
        String deIndustrial = nuevaVersion(coordinadorInd, ind);
        String docente = crearDocente();
        String materia = crearMateria();
        crearClase(coordinadorSis, clase(deSistemas, materia, docente, 1, sesion("JUEVES", "14:00", "16:00"), sis))
                .andExpect(status().isOk());
        String choque = clase(deIndustrial, crearMateria(), docente, 1, sesion("JUEVES", "15:00", "17:00"), ind);

        crearClase(coordinadorInd, choque)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[?(@.codigo=='CONFLICTO_DOCENTE')].mensaje", contains(
                        "El docente ya tiene clase en ese horario: " + nombreDe(materia)
                                + " grupo 1 de Ingeniería en Sistemas (semestre 1).")));

        // Solo cuenta la versión vigente de la otra carrera: una nueva y vacía libera al docente.
        nuevaVersion(coordinadorSis, sis);
        crearClase(coordinadorInd, choque).andExpect(status().isOk());
    }

    @Test
    void laExportacionDeUnaVersionNoCuentaLasCompartidasDeOtraCarrera() throws Exception {
        String deSistemas = nuevaVersion(coordinadorSis, sis);
        String deIndustrial = nuevaVersion(coordinadorInd, ind);
        String materia = crearMateria();
        // Sin docente: la validación de quien la exporte la tiene que señalar.
        crearClase(coordinadorSis, clase(deSistemas, materia, null, 1, lunes(), sis, ind))
                .andExpect(status().isOk());
        String nombre = nombreDe(materia);

        mockMvc.perform(con(get("/api/exportaciones/" + deSistemas + "/validacion"), coordinadorSis))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensajes[*].mensaje", hasItem(containsString(nombre))));
        mockMvc.perform(con(get("/api/exportaciones/" + deIndustrial + "/validacion"), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensajes[*].mensaje", not(hasItem(containsString(nombre)))));
    }

    private ResultActions crearVersion(String token, String carrera) throws Exception {
        return mockMvc.perform(con(post("/api/horario-versiones"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"carreraId\":\"" + carrera + "\"}"));
    }

    private String nuevaVersion(String token, String carrera) throws Exception {
        String id = idDe(crearVersion(token, carrera));
        versionesCreadas.push(new Creada(id, token));
        return id;
    }

    private String duplicar(String token, String version) throws Exception {
        String id = idDe(mockMvc.perform(con(post("/api/horario-versiones/" + version + "/duplicar"), token)));
        versionesCreadas.push(new Creada(id, token));
        return id;
    }

    private int numeroDe(String version) throws Exception {
        return JsonPath.read(mockMvc.perform(con(get("/api/horario-versiones/" + version), tokenAdmin()))
                .andReturn().getResponse().getContentAsString(), "$.numeroVersion");
    }

    private String crearSemestreDeSistemas(int semestre) throws Exception {
        return idDe(mockMvc.perform(con(post("/api/carreras"), tokenAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"SIS\",\"semestre\":" + semestre + ",\"nombre\":\"Ingeniería en Sistemas\"}")));
    }

    private String crearMateria() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        return idDe(mockMvc.perform(con(post("/api/materias"), coordinadorSis)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"V" + sufijo + "\",\"nombre\":\"Compartida " + sufijo + "\",\"horasSemanales\":6,"
                        + "\"horasTotales\":96,\"modalidadTentativa\":\"PRESENCIAL\",\"esIntocable\":false,"
                        + "\"nivelAcademico\":1}")));
    }

    private String nombreDe(String materia) throws Exception {
        return JsonPath.read(mockMvc.perform(con(get("/api/materias/" + materia), tokenAdmin()))
                .andReturn().getResponse().getContentAsString(), "$.nombre");
    }

    private String crearDocente() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        return idDe(mockMvc.perform(con(post("/api/docentes"), tokenAdmin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombres\":\"Entre\",\"apellidos\":\"Carreras\",\"correoInstitucional\":\"entre-" + sufijo
                        + "@uam.edu.ni\",\"telefono\":\"5555-5555\",\"ultimoGradoAcad\":\"MAESTRIA\","
                        + "\"estadoCivil\":\"SOLTERO\",\"domicilio\":\"Managua\",\"sexo\":\"FEMENINO\"}")));
    }

    private ResultActions crearClase(String token, String json) throws Exception {
        return mockMvc.perform(con(post("/api/clases-programadas"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String clase(String version, String materia, String docente, int grupo, String sesiones,
                                String... carreras) {
        return "{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materia + "\","
                + (docente == null ? "" : "\"docenteId\":\"" + docente + "\",")
                + "\"carreraIds\":[\"" + String.join("\",\"", carreras) + "\"],\"numeroGrupo\":" + grupo + ","
                + "\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[" + sesiones + "]}";
    }

    private static String sesion(String dia, String inicio, String fin) {
        return "{\"diaSemana\":\"" + dia + "\",\"horaInicio\":\"" + inicio + "\",\"horaFin\":\"" + fin + "\"}";
    }

    private static String lunes() {
        return sesion("LUNES", "08:00", "10:00");
    }

    private String idDe(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
    }
}
