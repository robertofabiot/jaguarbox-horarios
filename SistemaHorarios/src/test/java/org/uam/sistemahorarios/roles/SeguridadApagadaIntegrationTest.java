package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Con la seguridad apagada (como la usa hoy el frontend) la API sigue abierta y sin filtros por rol.
 */
@SpringBootTest(properties = "app.security.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeguridadApagadaIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void laApiQuedaAbiertaSinToken() throws Exception {
        mockMvc.perform(get("/api/usuarios")).andExpect(status().isOk());
        mockMvc.perform(get("/api/carreras")).andExpect(status().isOk());
        mockMvc.perform(get("/api/horario-versiones")).andExpect(status().isOk());
        mockMvc.perform(get("/api/docentes")).andExpect(status().isOk());
    }

    @Test
    void sinSesionLaVersionUsaElUsuarioQueMandaElCliente() throws Exception {
        String versiones = mockMvc.perform(get("/api/horario-versiones")).andReturn().getResponse().getContentAsString();
        String usuarioId = JsonPath.read(versiones, "$[0].usuario.id");
        String periodoId = JsonPath.read(versiones, "$[0].periodoAcademico.id");
        String carreraId = JsonPath.read(versiones, "$[0].carrera.id");

        mockMvc.perform(post("/api/horario-versiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":\"" + usuarioId + "\",\"periodoAcademicoId\":\"" + periodoId
                                + "\",\"carreraId\":\"" + carreraId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.id").value(usuarioId));
        mockMvc.perform(post("/api/horario-versiones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodoAcademicoId\":\"" + periodoId + "\",\"carreraId\":\"" + carreraId + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
