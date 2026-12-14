package org.uam.sistemahorarios;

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

    @Test
    void elRegistroPublicoYaNoExiste() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreCompleto\":\"Intruso\",\"correo\":\"intruso@uam.edu.ni\","
                                + "\"password\":\"123456\",\"rol\":\"ADMINISTRADOR\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(login("intruso@uam.edu.ni", "123456"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sinTokenLaApiResponde401() throws Exception {
        mockMvc.perform(get("/api/carreras"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void conUnTokenInvalidoLaApiResponde401() throws Exception {
        mockMvc.perform(get("/api/carreras").header("Authorization", "Bearer token.invalido.123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void conUnTokenValidoLaApiResponde() throws Exception {
        String respuesta = mockMvc.perform(login("admin@uam.edu.ni", "clave-de-prueba"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(respuesta, "$.token");

        mockMvc.perform(get("/api/carreras").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void elTokenDeUnaCuentaDesactivadaDejaDeServir() throws Exception {
        String tokenAdmin = token("admin@uam.edu.ni", "clave-de-prueba");
        String creado = mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreCompleto\":\"Coordinadora\",\"correo\":\"desactivada@uam.edu.ni\","
                                + "\"password\":\"clave-123\",\"rol\":\"COORDINADOR\",\"codigoCarrera\":\"SIS\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(creado, "$.id");
        String tokenDesactivada = token("desactivada@uam.edu.ni", "clave-123");

        mockMvc.perform(post("/api/usuarios/" + id + "/desactivar").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/carreras").header("Authorization", "Bearer " + tokenDesactivada))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(login("desactivada@uam.edu.ni", "clave-123"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detalles[0]")
                        .value("Tu cuenta está desactivada. Pide al administrador que la active."));
    }

    private String token(String correo, String password) throws Exception {
        String respuesta = mockMvc.perform(login(correo, password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private org.springframework.test.web.servlet.RequestBuilder login(String correo, String password) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\",\"password\":\"" + password + "\"}");
    }
}
