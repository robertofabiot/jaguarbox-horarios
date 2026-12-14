package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Con sesión, el creador y el último en modificar una versión salen de la sesión, no del body.
 */
class UsuarioDeVersionIntegrationTest extends PruebaConSesion {

    private String coordinador;
    private String coordinadorId;
    private String adminId;
    private String periodoId;

    @BeforeEach
    void setUp() throws Exception {
        coordinador = sesionCoordinador("SIS");
        coordinadorId = JsonPath.read(mockMvc.perform(con(get("/api/auth/me"), coordinador))
                .andReturn().getResponse().getContentAsString(), "$.id");
        adminId = JsonPath.read(mockMvc.perform(con(get("/api/auth/me"), tokenAdmin()))
                .andReturn().getResponse().getContentAsString(), "$.id");
        String versiones = mockMvc.perform(con(get("/api/horario-versiones"), tokenAdmin()))
                .andReturn().getResponse().getContentAsString();
        periodoId = JsonPath.read(versiones, "$[0].periodoAcademico.id");
    }

    @Test
    void laVersionQuedaANombreDeQuienLaCreaAunqueElBodyDigaOtraCosa() throws Exception {
        mockMvc.perform(con(post("/api/horario-versiones"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(version(adminId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.id").value(coordinadorId))
                .andExpect(jsonPath("$.modificadoPor.id").value(coordinadorId));
    }

    @Test
    void alEditarlaCambiaQuienLaModificoPeroNoElCreador() throws Exception {
        String creada = mockMvc.perform(con(post("/api/horario-versiones"), coordinador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(version(null)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(creada, "$.id");
        int numero = JsonPath.read(creada, "$.numeroVersion");

        String otro = sesionCoordinador("SIS");
        String otroId = JsonPath.read(mockMvc.perform(con(get("/api/auth/me"), otro))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(con(put("/api/horario-versiones/" + id), otro)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(version(adminId).replace("{", "{\"numeroVersion\":" + numero + ",")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.id").value(coordinadorId))
                .andExpect(jsonPath("$.modificadoPor.id").value(otroId));
    }

    @Test
    void laCopiaDeUnaVersionEsDeQuienLaDuplica() throws Exception {
        mockMvc.perform(con(post("/api/horario-versiones/" + idVersionInicial() + "/duplicar"), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.id").value(coordinadorId));
    }

    private String version(String usuarioId) throws Exception {
        return "{" + (usuarioId == null ? "" : "\"usuarioId\":\"" + usuarioId + "\",")
                + "\"periodoAcademicoId\":\"" + periodoId + "\",\"carreraId\":\"" + idCarrera("SIS", 1)
                + "\",\"observaciones\":\"Prueba\"}";
    }
}
