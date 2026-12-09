package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "app.security.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SemestresCarreraIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unaCarreraPuedeTenerVariosSemestresPeroNoRepetirlos() throws Exception {
        String segundoSemestre = "{\"nombre\":\"Ingeniería Civil\",\"codigo\":\"CIV\",\"semestre\":2}";

        mockMvc.perform(crear("{\"nombre\":\"Ingeniería Civil\",\"codigo\":\"CIV\",\"semestre\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(crear(segundoSemestre))
                .andExpect(status().isOk());
        mockMvc.perform(crear(segundoSemestre))
                .andExpect(status().isConflict());
    }

    private org.springframework.test.web.servlet.RequestBuilder crear(String json) {
        return post("/api/carreras").contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
