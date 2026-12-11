package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base para probar permisos con la seguridad encendida, iniciando sesión con usuarios reales.
 */
@SpringBootTest(properties = {
        "app.security.enabled=true",
        "app.seed.password=clave-de-prueba"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class PruebaConSesion {

    protected static final String CLAVE = "clave-de-prueba";

    @Autowired
    protected MockMvc mockMvc;

    protected String token(String correo, String password) throws Exception {
        String respuesta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    protected String tokenAdmin() throws Exception {
        return token("admin@uam.edu.ni", CLAVE);
    }

    /** Crea un usuario con el administrador y devuelve el token de una sesión suya. */
    protected String sesionDe(String rol, String ambitoJson) throws Exception {
        String correo = rol.toLowerCase() + "-" + UUID.randomUUID() + "@uam.edu.ni";
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreCompleto\":\"Prueba\",\"correo\":\"" + correo + "\",\"password\":\"" + CLAVE
                                + "\",\"rol\":\"" + rol + "\"" + ambitoJson + "}"))
                .andExpect(status().isOk());
        return token(correo, CLAVE);
    }

    protected String sesionCoordinador(String codigoCarrera) throws Exception {
        return sesionDe("COORDINADOR", ",\"codigoCarrera\":\"" + codigoCarrera + "\"");
    }

    protected String sesionDecano(String facultadId) throws Exception {
        return sesionDe("DECANO", ",\"facultadId\":\"" + facultadId + "\"");
    }

    protected String idFia() throws Exception {
        String facultades = mockMvc.perform(get("/api/facultades").header("Authorization", "Bearer " + tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(facultades, "$[?(@.codigo == 'FIA')].id");
        return ids.get(0);
    }

    protected String idPeriodoActivo() throws Exception {
        String periodo = mockMvc.perform(get("/api/periodos-academicos/activo").header("Authorization", "Bearer " + tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(periodo, "$.id");
    }

    protected String idVersionInicial() throws Exception {
        return idVersionInicial("SIS", 1);
    }

    /** La versión 1 de una carrera-semestre en el período activo. */
    protected String idVersionInicial(String codigo, int semestre) throws Exception {
        String versiones = mockMvc.perform(get("/api/horario-versiones").param("periodoId", idPeriodoActivo())
                        .param("carreraId", idCarrera(codigo, semestre))
                        .header("Authorization", "Bearer " + tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(versiones, "$[?(@.numeroVersion == 1)].id");
        return ids.get(0);
    }

    protected String idCarrera(String codigo, int semestre) throws Exception {
        String carreras = mockMvc.perform(get("/api/carreras").header("Authorization", "Bearer " + tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> ids = JsonPath.read(carreras,
                "$[?(@.codigo == '" + codigo + "' && @.semestre == " + semestre + ")].id");
        return ids.get(0);
    }

    protected static MockHttpServletRequestBuilder con(MockHttpServletRequestBuilder peticion, String token) {
        return peticion.header("Authorization", "Bearer " + token);
    }
}
