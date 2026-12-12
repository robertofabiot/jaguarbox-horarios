package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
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


    // --- importación de la lista ---

    @Test
    void revisarNoGuardaNada() throws Exception {
        periodoNuevoId = periodoNuevo();
        String existente = docente("cambia");
        String correoNuevo = correoNuevo();
        byte[] lista = xlsx(ENCABEZADOS,
                fila(correoNuevo, "Recién", "Llegado", null, "Maestría", "Femenino", "Soltero(a)"),
                fila(correoDe(existente), "Cambia", "Apellido distinto", null, "Maestría", "Femenino", "Soltero(a)"));

        importar(admin, periodoNuevoId, lista, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmada").value(false))
                .andExpect(jsonPath("$.periodo").value("Semestre I - 2093"))
                .andExpect(jsonPath("$.nuevos.length()").value(1))
                .andExpect(jsonPath("$.nuevos[0].correoInstitucional").value(correoNuevo))
                .andExpect(jsonPath("$.nuevos[0].id").doesNotExist())
                .andExpect(jsonPath("$.actualizados.length()").value(1))
                .andExpect(jsonPath("$.actualizados[0].id").value(existente))
                .andExpect(jsonPath("$.errores.length()").value(0));

        mockMvc.perform(con(get("/api/docentes"), admin))
                .andExpect(jsonPath("$[?(@.correoInstitucional == '" + correoNuevo + "')]").isEmpty());
        mockMvc.perform(con(get("/api/docentes/" + existente), admin))
                .andExpect(jsonPath("$.apellidos").value("Del semestre"));
        mockMvc.perform(con(get("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(jsonPath("$.listaDocentesImportada").value(false));
    }

    @Test
    void confirmarAplicaLaListaYDejaDisponiblesSoloALosQueVienenEnElla() throws Exception {
        periodoNuevoId = periodoNuevo();
        String existente = docente("cambia");
        String fuera = docente("fuera");
        String correoNuevo = correoNuevo();
        byte[] lista = xlsx(ENCABEZADOS,
                fila(correoNuevo, "Recién", "Llegado", null, "Maestría", "Femenino", "Soltero(a)"),
                fila(correoDe(existente), "Cambia", "Apellido distinto", null, "Maestría", "Femenino", "Soltero(a)"));

        String respuesta = importar(admin, periodoNuevoId, lista, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmada").value(true))
                .andExpect(jsonPath("$.nuevos[0].id").isNotEmpty())
                .andExpect(jsonPath("$.noDisponibles[?(@.id == '" + fuera + "')]").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String idNuevo = JsonPath.read(respuesta, "$.nuevos[0].id");
        assertEquals(Set.of(idNuevo, existente), idsDeDocentes("/api/docentes/activos?periodoId=" + periodoNuevoId));
        mockMvc.perform(con(get("/api/docentes/" + existente), admin))
                .andExpect(jsonPath("$.apellidos").value("Apellido distinto"));
        mockMvc.perform(con(get("/api/docentes/" + fuera), admin))
                .andExpect(status().isOk());
        mockMvc.perform(con(get("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(jsonPath("$.listaDocentesImportada").value(true));
    }

    @Test
    void unaListaConErroresNoSePuedeConfirmar() throws Exception {
        periodoNuevoId = periodoNuevo();
        String repetido = correoNuevo();
        byte[] lista = xlsx(ENCABEZADOS,
                fila(correoNuevo(), null, "Sin nombre", null, "Maestría", "Femenino", "Soltero(a)"),
                fila(correoNuevo(), "Sexo", "Equivocado", null, "Maestría", "X", "Soltero(a)"),
                fila(repetido, "Primero", "Del correo", null, "Maestría", "Femenino", "Soltero(a)"),
                fila(repetido, "Segundo", "Del correo", null, "Maestría", "Femenino", "Soltero(a)"));

        importar(admin, periodoNuevoId, lista, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errores.length()").value(3))
                .andExpect(jsonPath("$.errores[0].fila").value(2))
                .andExpect(jsonPath("$.errores[0].mensaje").value("Falta el dato Nombres."))
                .andExpect(jsonPath("$.errores[1].fila").value(3))
                .andExpect(jsonPath("$.errores[1].mensaje", containsString("Sexo: \"X\" no es un valor válido. Usa: Masculino, Femenino.")))
                .andExpect(jsonPath("$.errores[2].fila").value(5))
                .andExpect(jsonPath("$.errores[2].mensaje").value("El correo " + repetido + " se repite en la fila 4."));

        importar(admin, periodoNuevoId, lista, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("IMPORTACION_CON_ERRORES"))
                .andExpect(jsonPath("$[0].mensaje", containsString("3 fila(s) con errores")));
        mockMvc.perform(con(get("/api/docentes"), admin))
                .andExpect(jsonPath("$[?(@.correoInstitucional == '" + repetido + "')]").isEmpty());
        mockMvc.perform(con(get("/api/periodos-academicos/" + periodoNuevoId), admin))
                .andExpect(jsonPath("$.listaDocentesImportada").value(false));
    }

    @Test
    void sinUnaColumnaObligatoriaLaRevisionFalla() throws Exception {
        periodoNuevoId = periodoNuevo();
        String[] sinApellidos = {"Correo institucional*", "Nombres*", "Grado académico*", "Sexo*", "Estado civil*"};
        byte[] lista = xlsx(sinApellidos, new String[]{correoNuevo(), "Ana", "Maestría", "Femenino", "Soltero(a)"});

        importar(admin, periodoNuevoId, lista, false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("Falta la columna Apellidos* en la lista."));
    }

    @Test
    void unArchivoQueNoEsXlsxOSinDocentesSeRechaza() throws Exception {
        periodoNuevoId = periodoNuevo();

        importar(admin, periodoNuevoId, "esto no es un excel".getBytes(), false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("No se pudo leer el archivo. Usa la plantilla en formato .xlsx."));
        importar(admin, periodoNuevoId, xlsx(ENCABEZADOS), false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("La lista no tiene docentes."));
    }

    @Test
    void losEnumsSeAceptanPorEtiquetaONombreSinTildesNiMayusculas() throws Exception {
        periodoNuevoId = periodoNuevo();
        byte[] lista = xlsx(ENCABEZADOS,
                fila(correoNuevo(), "Uno", "Por etiqueta", null, "maestria", "Femenino", "casada"),
                fila(correoNuevo(), "Dos", "Por nombre", null, "DOCTORADO", "MASCULINO", "VIUDO"),
                fila(correoNuevo(), "Tres", "Con sufijo", null, "Ingeniería", "masculino", "Divorciado(a)"));

        importar(admin, periodoNuevoId, lista, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errores.length()").value(0))
                .andExpect(jsonPath("$.nuevos.length()").value(3));
    }

    @Test
    void laExperienciaDebeSerUnEnteroNoNegativo() throws Exception {
        periodoNuevoId = periodoNuevo();
        String[] buena = fila(correoNuevo(), "Buena", "Experiencia", null, "Maestría", "Femenino", "Soltero(a)");
        buena[9] = "5";
        String[] conDecimales = fila(correoNuevo(), "Mala", "Experiencia", null, "Maestría", "Femenino", "Soltero(a)");
        conDecimales[10] = "2.5";

        importar(admin, periodoNuevoId, xlsx(ENCABEZADOS, buena, conDecimales), false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nuevos.length()").value(1))
                .andExpect(jsonPath("$.errores.length()").value(1))
                .andExpect(jsonPath("$.errores[0].fila").value(3))
                .andExpect(jsonPath("$.errores[0].mensaje").value("Experiencia laboral debe ser un número entero mayor o igual a 0."));
    }

    @Test
    void laCedulaSeGuardaNormalizadaYNoSePuedeRepetir() throws Exception {
        periodoNuevoId = periodoNuevo();
        // Con guiones, con espacios o sin nada: es la misma cédula, y se guarda de una sola forma.
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String escrita = "001-" + token.substring(0, 6) + "-" + token.substring(6) + "a";
        String conEspacios = "001 " + token.substring(0, 6) + " " + token.substring(6) + "a";
        String normalizada = "001" + token.toUpperCase() + "A";
        String legible = "001-" + token.substring(0, 6).toUpperCase() + "-" + token.substring(6).toUpperCase() + "A";
        byte[] lista = xlsx(ENCABEZADOS,
                fila(correoNuevo(), "Con", "Cédula", escrita, "Maestría", "Femenino", "Soltero(a)"));

        String id = JsonPath.read(importar(admin, periodoNuevoId, lista, true)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.nuevos[0].id");

        mockMvc.perform(con(get("/api/docentes/" + id), admin))
                .andExpect(jsonPath("$.cedula").value(normalizada));
        importar(admin, periodoNuevoId, xlsx(ENCABEZADOS,
                fila(correoNuevo(), "Otro", "Docente", escrita, "Maestría", "Femenino", "Soltero(a)")), false)
                .andExpect(jsonPath("$.errores.length()").value(1))
                .andExpect(jsonPath("$.errores[0].mensaje", containsString("La cédula " + legible + " ya la tiene Con Cédula, con otro correo.")));
        mockMvc.perform(con(post("/api/docentes"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Otro", correoNuevo()).replace("}", ",\"cedula\":\"" + conEspacios + "\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("Ya existe un docente con la cédula " + legible + "."));
        mockMvc.perform(con(post("/api/docentes"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Otro", correoNuevo()).replace("}", ",\"cedula\":\"" + normalizada + "\"}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unaCeldaOpcionalVaciaDejaElDatoComoEstaba() throws Exception {
        periodoNuevoId = periodoNuevo();
        String existente = docente("igual");
        mockMvc.perform(con(put("/api/docentes/" + existente), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("igual", correoDe(existente)).replace("}", ",\"telefono\":\"5555-5555\"}")))
                .andExpect(status().isOk());

        importar(admin, periodoNuevoId, xlsx(ENCABEZADOS,
                fila(correoDe(existente).toUpperCase(), "igual", "Del semestre", null, "Maestría", "Femenino", "Soltero(a)")), true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sinCambios[0].id").value(existente))
                .andExpect(jsonPath("$.actualizados.length()").value(0));
        mockMvc.perform(con(get("/api/docentes/" + existente), admin))
                .andExpect(jsonPath("$.telefono").value("5555-5555"));
    }

    @Test
    void soloElAdministradorImportaYLaPlantillaLaVeCualquiera() throws Exception {
        periodoNuevoId = periodoNuevo();
        byte[] lista = xlsx(ENCABEZADOS, fila(correoNuevo(), "Ana", "Sola", null, "Maestría", "Femenino", "Soltero(a)"));

        importar(coordinador, periodoNuevoId, lista, false).andExpect(status().isForbidden());
        importar(coordinador, periodoNuevoId, lista, true).andExpect(status().isForbidden());

        byte[] plantilla = mockMvc.perform(con(get("/api/periodos-academicos/docentes/plantilla"), coordinador))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("plantilla-docentes.xlsx")))
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(plantilla))) {
            List<String> encabezados = new ArrayList<>();
            libro.getSheet("Docentes").getRow(0).forEach(celda -> encabezados.add(celda.getStringCellValue()));
            assertEquals(List.of(ENCABEZADOS), encabezados);
            assertEquals("Grado académico", libro.getSheet("Valores").getRow(0).getCell(0).getStringCellValue());
        }
        // La plantilla con su ejemplo se puede revisar tal cual.
        importar(admin, periodoNuevoId, plantilla, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errores.length()").value(0));
    }

    @Test
    void laImportacionAvisaQueDocentesNoDisponiblesTienenClases() throws Exception {
        String docente = docente("concclases");
        String materia = materia();
        String version = idVersionInicial();
        crearClase(version, materia, docente, "LUNES", 1).andExpect(status().isOk());
        byte[] lista = xlsx(ENCABEZADOS, fila(correoNuevo(), "Único", "En la lista", null, "Maestría", "Femenino", "Soltero(a)"));

        importar(admin, periodoActivoId, lista, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noDisponiblesConClases[?(@.docente.id == '" + docente + "')].clases[0].materia")
                        .value("Materia del semestre"))
                .andExpect(jsonPath("$.noDisponiblesConClases[?(@.docente.id == '" + docente + "')].clases[0].numeroGrupo")
                        .value(1))
                .andExpect(jsonPath("$.noDisponiblesConClases[?(@.docente.id == '" + docente + "')].clases[0].numeroVersion")
                        .value(1))
                .andExpect(jsonPath("$.noDisponiblesConClases[?(@.docente.id == '" + docente + "')].clases[0].carrera")
                        .value(hasItem(containsString("Sistemas"))));
        mockMvc.perform(con(get("/api/exportaciones/" + version + "/validacion"), coordinador))
                .andExpect(jsonPath("$.mensajes[*].codigo", not(hasItem("DOCENTE_NO_DISPONIBLE"))));

        importar(admin, periodoActivoId, lista, true).andExpect(status().isOk());

        mockMvc.perform(con(get("/api/exportaciones/" + version + "/validacion"), coordinador))
                .andExpect(jsonPath("$.mensajes[*].codigo", hasItem("DOCENTE_NO_DISPONIBLE")));
        crearClase(version, materia, docente, "MARTES", 2)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("DOCENTE_NO_DISPONIBLE"));
        marcar(admin, periodoActivoId, docente, true).andExpect(status().isNoContent());
        crearClase(version, materia, docente, "MARTES", 2).andExpect(status().isOk());
    }

    // --- ayudas ---

    private static final String[] ENCABEZADOS = {"Correo institucional*", "Nombres*", "Apellidos*", "Cédula",
            "Grado académico*", "Sexo*", "Estado civil*", "Teléfono", "Domicilio", "Experiencia docente",
            "Experiencia laboral"};

    private ResultActions importar(String token, String periodo, byte[] archivo, boolean confirmar) throws Exception {
        return mockMvc.perform(multipart("/api/periodos-academicos/" + periodo + "/docentes/importar")
                .file(new MockMultipartFile("archivo", "lista.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", archivo))
                .param("confirmar", String.valueOf(confirmar))
                .header("Authorization", "Bearer " + token));
    }

    private static String correoNuevo() {
        return "lista-" + UUID.randomUUID() + "@uam.edu.ni";
    }

    private static String[] fila(String correo, String nombres, String apellidos, String cedula, String grado,
                                 String sexo, String estadoCivil) {
        return new String[]{correo, nombres, apellidos, cedula, grado, sexo, estadoCivil, null, null, null, null};
    }

    /** Arma un .xlsx con los encabezados en la fila 1. Los valores null quedan como celdas vacías. */
    private static byte[] xlsx(String[] encabezados, String[]... filas) throws Exception {
        try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Docentes");
            escribir(hoja.createRow(0), encabezados);
            for (int i = 0; i < filas.length; i++) {
                escribir(hoja.createRow(i + 1), filas[i]);
            }
            libro.write(salida);
            return salida.toByteArray();
        }
    }

    private static void escribir(Row destino, String[] valores) {
        for (int i = 0; i < valores.length; i++) {
            if (valores[i] == null) {
                continue;
            }
            // Los números de las últimas columnas se escriben como números, como los pondría Excel.
            if (i >= 9 && valores[i].matches("\\d+(\\.\\d+)?")) {
                destino.createCell(i).setCellValue(Double.parseDouble(valores[i]));
            } else {
                destino.createCell(i).setCellValue(valores[i]);
            }
        }
    }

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
