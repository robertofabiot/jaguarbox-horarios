package org.uam.sistemahorarios.roles;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * Con un servidor real, porque MockMvc no reenvía los errores a /error y no ve el problema:
 * un usuario con sesión al que le falta el rol debe recibir 403, no 401. El frontend toma
 * cualquier 401 como sesión vencida y manda al login.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "app.security.enabled=true",
        "app.seed.password=clave-de-prueba"
})
@ActiveProfiles("test")
class CodigosDeErrorIntegrationTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int puerto;

    @Test
    void sinElRolNecesarioLaApiResponde403() throws Exception {
        String decano = token("decano@uam.edu.ni");
        String admin = token("admin@uam.edu.ni");

        assertThat(pedir("GET", "/api/usuarios", decano).statusCode()).isEqualTo(403);
        assertThat(pedir("DELETE", "/api/clases-programadas/" + java.util.UUID.randomUUID(), admin).statusCode())
                .isEqualTo(403);
    }

    @Test
    void sinSesionLaApiSigueRespondiendo401() throws Exception {
        assertThat(pedir("GET", "/api/carreras", null).statusCode()).isEqualTo(401);
    }

    private String token(String correo) throws Exception {
        HttpResponse<String> respuesta = http.send(HttpRequest.newBuilder(uri("/api/auth/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"correo\":\"" + correo + "\",\"password\":\"clave-de-prueba\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(respuesta.statusCode()).isEqualTo(200);
        return JsonPath.read(respuesta.body(), "$.token");
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(uri(ruta))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String ruta) {
        return URI.create("http://localhost:" + puerto + ruta);
    }
}
