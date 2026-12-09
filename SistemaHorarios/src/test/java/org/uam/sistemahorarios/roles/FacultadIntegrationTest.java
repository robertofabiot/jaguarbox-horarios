package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.repository.CarreraRepository;

@SpringBootTest(properties = "app.security.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FacultadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CarreraRepository carreraRepository;

    @Test
    void lasCarrerasSembradasPertenecenALaFia() throws Exception {
        mockMvc.perform(get("/api/carreras"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].facultad.codigo").value("FIA"));
    }

    @Test
    void editarUnaCarreraSinEnviarLaFacultadLaConserva() throws Exception {
        Carrera carrera = carreraRepository.findAll().get(0);

        mockMvc.perform(put("/api/carreras/" + carrera.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + carrera.getNombre() + "\",\"codigo\":\"" + carrera.getCodigo()
                                + "\",\"semestre\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semestre").value(2))
                .andExpect(jsonPath("$.facultad.codigo").value("FIA"));
    }

    @Test
    void seCreaUnaFacultadYSeAsignaAUnaCarrera() throws Exception {
        String respuesta = mockMvc.perform(post("/api/facultades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Facultad de Humanidades\",\"codigo\":\"FH\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String facultadId = com.jayway.jsonpath.JsonPath.read(respuesta, "$.id");

        mockMvc.perform(post("/api/carreras")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Psicología\",\"codigo\":\"PSI\",\"semestre\":1,"
                                + "\"facultad\":{\"id\":\"" + facultadId + "\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facultad.codigo").value("FH"));
    }
}
