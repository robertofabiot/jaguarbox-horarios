package org.uam.sistemahorarios;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "app.security.enabled=true",
        "app.seed.admin-correo=admin@uam.edu.ni",
        "app.seed.password=clave-de-prueba"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AutenticacionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void elAdministradorSembradoPuedeIniciarSesion() throws Exception {
        mockMvc.perform(login("admin@uam.edu.ni", "clave-de-prueba"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.rol").value("ADMINISTRADOR"));
    }

    @Test
    void unaContrasenaIncorrectaResponde401() throws Exception {
        mockMvc.perform(login("admin@uam.edu.ni", "otra-clave"))
                .andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.RequestBuilder login(String correo, String password) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\",\"password\":\"" + password + "\"}");
    }
}
