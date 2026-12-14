package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * El grupo de cada clase es una entidad con su número y sus estudiantes (#11), y las sesiones
 * guardan el salón asignado (#4). Cada prueba trabaja en un semestre de Industrial propio, que se
 * borra al final con sus clases.
 */
class GruposYAulasIntegrationTest extends PruebaConSesion {

    private static final AtomicInteger SEMESTRE = new AtomicInteger(40);

    private String admin;
    private String coordinadorInd;
    private String carrera;
    private String version;
    private String materia;
    private int semestre;
    private final List<String> salones = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        admin = tokenAdmin();
        coordinadorInd = sesionCoordinador("IND");
        semestre = SEMESTRE.incrementAndGet();
        carrera = idDe(mockMvc.perform(con(post("/api/carreras"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Ingeniería Industrial\",\"codigo\":\"IND\",\"semestre\":" + semestre + "}")));
        version = idVersionInicial("IND", semestre);
        materia = idDe(mockMvc.perform(con(post("/api/materias"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"G" + System.nanoTime() % 1_000_000_000L + "\",\"nombre\":\"Materia de grupos\","
                        + "\"horasSemanales\":2,\"horasTotales\":32,\"modalidadTentativa\":\"PRESENCIAL\","
                        + "\"nivelAcademico\":1}")));
    }

    @AfterEach
    void limpiar() throws Exception {
        // Borrar el semestre se lleva sus clases y sus versiones.
        mockMvc.perform(con(delete("/api/carreras/" + carrera), coordinadorInd));
        mockMvc.perform(con(delete("/api/materias/" + materia), coordinadorInd));
        for (String salon : salones) {
            mockMvc.perform(con(delete("/api/salones/" + salon), admin));
        }
    }

    @Test
    void elGrupoTraeSuNumeroYSusEstudiantes() throws Exception {
        String clase = idDe(crearClase(2, 35, sesion("LUNES", "08:00", "10:00")));

        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grupo.numero").value(2))
                .andExpect(jsonPath("$.grupo.cantidadEstudiantes").value(35))
                .andExpect(jsonPath("$.numeroGrupo").value(2));
        String grupoId = JsonPath.read(mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andReturn().getResponse().getContentAsString(), "$.grupo.id");

        mockMvc.perform(con(put("/api/clases-programadas/" + clase), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(claseJson(2, 40, sesion("LUNES", "08:00", "10:00"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grupo.id").value(grupoId))
                .andExpect(jsonPath("$.grupo.cantidadEstudiantes").value(40));

        String sinEstudiantes = idDe(crearClase(3, null, sesion("MARTES", "08:00", "10:00")));
        mockMvc.perform(con(get("/api/clases-programadas/" + sinEstudiantes), coordinadorInd))
                .andExpect(jsonPath("$.grupo.numero").value(3))
                .andExpect(jsonPath("$.grupo.cantidadEstudiantes").value(nullValue()));

        crearClase(4, -1, sesion("MIERCOLES", "08:00", "10:00")).andExpect(status().isBadRequest());
    }

    @Test
    void duplicarUnaVersionCopiaElGrupoYElSalon() throws Exception {
        String clase = idDe(crearClase(2, 35, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        asignar(clase, salon).andExpect(status().isOk());

        String copia = idDe(mockMvc.perform(con(post("/api/horario-versiones/" + version + "/duplicar"), coordinadorInd)));
        mockMvc.perform(con(get("/api/clases-programadas").param("horarioVersionId", copia), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].grupo.numero").value(2))
                .andExpect(jsonPath("$[0].grupo.cantidadEstudiantes").value(35))
                .andExpect(jsonPath("$[0].numeroGrupo").value(2))
                .andExpect(jsonPath("$[0].sesiones[0].salon.id").value(salon));
    }

    @Test
    void losTurnosYaNoSalenEnLosCatalogos() throws Exception {
        mockMvc.perform(con(get("/api/metadata/enums"), coordinadorInd))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turnos").doesNotExist());
    }

    @Test
    void soloElAdministradorAdministraLosSalones() throws Exception {
        String codigo = nuevoCodigo();
        String id = idDe(mockMvc.perform(con(post("/api/salones"), admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(salonJson(codigo, 30))));
        salones.add(id);

        mockMvc.perform(con(post("/api/salones"), coordinadorInd)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(salonJson(nuevoCodigo(), 30)))
                .andExpect(status().isForbidden());
        mockMvc.perform(con(delete("/api/salones/" + id), coordinadorInd)).andExpect(status().isForbidden());
        mockMvc.perform(con(get("/api/salones"), sesionDecano(idFia())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", hasItem(codigo)));
    }

    @Test
    void elCoordinadorAsignaUnSalonALaSesionDeSuClase() throws Exception {
        String clase = idDe(crearClase(2, 20, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);

        asignar(clase, salon)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.advertencias", hasSize(0)))
                .andExpect(jsonPath("$.salon.id").value(salon))
                .andExpect(jsonPath("$.sesionId").value(sesionDe(clase)));
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andExpect(jsonPath("$.sesiones[0].salon.codigo").value(codigoDe(salon)));
    }

    @Test
    void unSalonOcupadoNoSeAsignaEnHorasQueSeCruzan() throws Exception {
        String ocupa = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        asignar(ocupa, salon).andExpect(status().isOk());

        String otra = idDe(crearClase(3, null, sesion("LUNES", "09:00", "11:00")));
        asignar(otra, salon)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("SALON_OCUPADO"))
                .andExpect(jsonPath("$[0].mensaje").value("El salón " + codigoDe(salon)
                        + " ya está ocupado el lunes de 08:00 a 10:00 por Materia de grupos, grupo 2 "
                        + "(Ingeniería Industrial (semestre " + semestre + "))."));

        String sinCruce = idDe(crearClase(4, null, sesion("LUNES", "10:00", "12:00")));
        asignar(sinCruce, salon).andExpect(status().isOk());
    }

    @Test
    void losSalonesLibresNoIncluyenElOcupado() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String ocupado = crearSalon(40);
        String libre = crearSalon(40);
        asignar(clase, ocupado).andExpect(status().isOk());

        mockMvc.perform(con(get("/api/salones/libres"), coordinadorInd)
                        .param("periodoId", idPeriodoActivo()).param("dia", "LUNES")
                        .param("horaInicio", "09:00").param("horaFin", "11:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", not(hasItem(codigoDe(ocupado)))))
                .andExpect(jsonPath("$[*].codigo", hasItem(codigoDe(libre))));
        mockMvc.perform(con(get("/api/salones/libres"), coordinadorInd)
                        .param("periodoId", idPeriodoActivo()).param("dia", "LUNES")
                        .param("horaInicio", "10:00").param("horaFin", "09:00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void siElGrupoNoCabeSeAsignaIgualYSeAvisa() throws Exception {
        String clase = idDe(crearClase(2, 35, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(20);

        asignar(clase, salon)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.advertencias[0].codigo").value("SALON_PEQUENO"))
                .andExpect(jsonPath("$.advertencias[0].mensaje").value("El salón " + codigoDe(salon)
                        + " tiene capacidad para 20 y el grupo tiene 35 estudiantes."));
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andExpect(jsonPath("$.sesiones[0].salon.id").value(salon));
    }

    @Test
    void soloElCoordinadorDuenoAsignaSalones() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);

        asignar(clase, salon, sesionCoordinador("SIS")).andExpect(status().isForbidden());
        asignar(clase, salon, admin).andExpect(status().isForbidden());
    }

    @Test
    void enUnaVersionCerradaNoSeAsignan() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        cambiarEstado("EN_REVISION").andExpect(status().isOk());
        try {
            asignar(clase, salon)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$[0].codigo").value("VERSION_NO_EDITABLE"));
        } finally {
            cambiarEstado("BORRADOR");
        }
    }

    @Test
    void alCambiarLasSesionesElSalonSeConservaSiSigueLibre() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        asignar(clase, salon).andExpect(status().isOk());

        // Otra clase ocupa el salón el martes.
        String otra = idDe(crearClase(3, null, sesion("MARTES", "10:00", "12:00")));
        asignar(otra, salon).andExpect(status().isOk());

        actualizar(clase, 2, sesion(sesionDe(clase), "LUNES", "14:00", "16:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesiones[0].salon.id").value(salon));
        actualizar(clase, 2, sesion(sesionDe(clase), "MARTES", "11:00", "13:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesiones[0].salon").value(nullValue()));
    }

    @Test
    void cadaSesionConservaSuPropioSalon() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "09:00"), sesion("MIERCOLES", "08:00", "09:00")));
        String lunes = sesionDe(clase, 0);
        String miercoles = sesionDe(clase, 1);
        String salonLunes = crearSalon(40);
        String salonMiercoles = crearSalon(40);
        asignarA(clase, lunes, salonLunes).andExpect(status().isOk());
        asignarA(clase, miercoles, salonMiercoles).andExpect(status().isOk());

        // El lunes pasa al viernes, el miércoles queda igual y se agrega el jueves (la materia tiene 2 horas).
        actualizar(clase, 2,
                sesion(miercoles, "MIERCOLES", "08:00", "09:00"),
                sesion(lunes, "VIERNES", "08:00", "08:30"),
                sesion("JUEVES", "08:00", "08:30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesiones[?(@.diaSemana == 'VIERNES')].salon.id").value(hasItem(salonLunes)))
                .andExpect(jsonPath("$.sesiones[?(@.diaSemana == 'MIERCOLES')].salon.id").value(hasItem(salonMiercoles)))
                .andExpect(jsonPath("$.sesiones[?(@.diaSemana == 'JUEVES')].salon").value(hasItem(nullValue())));

        // Sin el id, una sesión cuenta como nueva y no tiene salón; el de la que se quita se pierde.
        actualizar(clase, 2, sesion("VIERNES", "08:00", "09:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sesiones", hasSize(1)))
                .andExpect(jsonPath("$.sesiones[0].salon").value(nullValue()));
    }

    @Test
    void quitarElSalonDejaLaSesionSinSalon() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        asignar(clase, salon).andExpect(status().isOk());

        mockMvc.perform(con(delete("/api/clases-programadas/" + clase + "/sesiones/" + sesionDe(clase) + "/salon"),
                        coordinadorInd))
                .andExpect(status().isNoContent());
        mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andExpect(jsonPath("$.sesiones[0].salon").value(nullValue()));
    }

    @Test
    void unaClaseBorradaYaNoOcupaSusSalones() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        asignar(clase, salon).andExpect(status().isOk());
        mockMvc.perform(con(delete("/api/clases-programadas/" + clase), coordinadorInd)).andExpect(status().isNoContent());

        String otra = idDe(crearClase(3, null, sesion("LUNES", "08:00", "10:00")));
        asignar(otra, salon).andExpect(status().isOk());
    }

    @Test
    void unSalonAsignadoNoSeBorra() throws Exception {
        String clase = idDe(crearClase(2, null, sesion("LUNES", "08:00", "10:00")));
        String salon = crearSalon(40);
        asignar(clase, salon).andExpect(status().isOk());

        mockMvc.perform(con(delete("/api/salones/" + salon), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("SALON_EN_USO"))
                .andExpect(jsonPath("$[0].mensaje").value("El salón " + codigoDe(salon)
                        + " está asignado a 1 sesión. Quítalo de ellas primero."));

        mockMvc.perform(con(delete("/api/clases-programadas/" + clase + "/sesiones/" + sesionDe(clase) + "/salon"),
                coordinadorInd)).andExpect(status().isNoContent());
        mockMvc.perform(con(delete("/api/salones/" + salon), admin)).andExpect(status().isNoContent());
    }

    // ---- ayudas ----

    private final java.util.Map<String, String> codigos = new java.util.HashMap<>();

    private static String nuevoCodigo() {
        return "T" + System.nanoTime() % 100_000_000L;
    }

    private static String salonJson(String codigo, int capacidad) {
        return "{\"codigo\":\"" + codigo + "\",\"edificio\":\"Edificio de prueba\",\"capacidad\":" + capacidad
                + ",\"tipo\":\"AULA_NORMAL\"}";
    }

    /** Crea un salón con código único y lo borra al final de la prueba. */
    private String crearSalon(int capacidad) throws Exception {
        String codigo = nuevoCodigo();
        String id = idDe(mockMvc.perform(con(post("/api/salones"), admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(salonJson(codigo, capacidad))));
        salones.add(id);
        codigos.put(id, codigo);
        return id;
    }

    private String codigoDe(String salon) {
        return codigos.get(salon);
    }

    /** El id de la primera sesión de la clase. */
    private String sesionDe(String clase) throws Exception {
        return sesionDe(clase, 0);
    }

    private String sesionDe(String clase, int posicion) throws Exception {
        return JsonPath.read(mockMvc.perform(con(get("/api/clases-programadas/" + clase), coordinadorInd))
                .andReturn().getResponse().getContentAsString(), "$.sesiones[" + posicion + "].id");
    }

    private ResultActions asignar(String clase, String salon) throws Exception {
        return asignar(clase, salon, coordinadorInd);
    }

    private ResultActions asignar(String clase, String salon, String token) throws Exception {
        return mockMvc.perform(con(put("/api/clases-programadas/" + clase + "/sesiones/" + sesionDe(clase) + "/salon"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"salonId\":\"" + salon + "\"}"));
    }

    private ResultActions actualizar(String clase, int grupo, String... sesiones) throws Exception {
        return mockMvc.perform(con(put("/api/clases-programadas/" + clase), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content(claseJson(grupo, null, sesiones)));
    }

    private ResultActions cambiarEstado(String estado) throws Exception {
        return mockMvc.perform(con(post("/api/horario-versiones/" + version + "/estado"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"" + estado + "\"}"));
    }

    private ResultActions crearClase(int grupo, Integer estudiantes, String... sesiones) throws Exception {
        return mockMvc.perform(con(post("/api/clases-programadas"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content(claseJson(grupo, estudiantes, sesiones)));
    }

    private String claseJson(int grupo, Integer estudiantes, String... sesiones) {
        return "{\"horarioVersionId\":\"" + version + "\",\"materiaId\":\"" + materia + "\","
                + "\"carreraIds\":[\"" + carrera + "\"],\"numeroGrupo\":" + grupo + ","
                + (estudiantes == null ? "" : "\"cantidadEstudiantes\":" + estudiantes + ",")
                + "\"modalidadAsignada\":\"PRESENCIAL\",\"sesiones\":[" + String.join(",", sesiones) + "]}";
    }

    private static String sesion(String dia, String inicio, String fin) {
        return "{\"diaSemana\":\"" + dia + "\",\"horaInicio\":\"" + inicio + "\",\"horaFin\":\"" + fin + "\"}";
    }

    /** Una sesión que reemplaza a la sesión {@code id} de la clase. */
    private static String sesion(String id, String dia, String inicio, String fin) {
        return "{\"id\":\"" + id + "\",\"diaSemana\":\"" + dia + "\",\"horaInicio\":\"" + inicio
                + "\",\"horaFin\":\"" + fin + "\"}";
    }

    private ResultActions asignarA(String clase, String sesion, String salon) throws Exception {
        return mockMvc.perform(con(put("/api/clases-programadas/" + clase + "/sesiones/" + sesion + "/salon"), coordinadorInd)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"salonId\":\"" + salon + "\"}"));
    }

    private static String idDe(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id");
    }
}
