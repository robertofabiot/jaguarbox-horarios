package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Las cuentas se desactivan en lugar de borrarse (#14): una desactivada no inicia sesión, no se
 * puede desactivar la propia ni dejar el sistema sin administradores.
 */
class CuentasIntegrationTest extends PruebaConSesion {

    @Test
    void lasCuentasNoSeBorran() throws Exception {
        String admin = tokenAdmin();
        String id = crearCuenta(admin, correoUnico("borrar"), "COORDINADOR", ",\"codigoCarrera\":\"SIS\"");

        mockMvc.perform(con(delete("/api/usuarios/" + id), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("CUENTA_NO_BORRABLE"));
        mockMvc.perform(con(get("/api/usuarios/" + id), admin)).andExpect(status().isOk());
    }

    @Test
    void elAdministradorNoPuedeDesactivarSuPropiaCuenta() throws Exception {
        String admin = tokenAdmin();

        mockMvc.perform(con(post("/api/usuarios/" + idAdminSembrado(admin) + "/desactivar"), admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$[0].codigo").value("CUENTA_PROPIA"));
    }

    @Test
    void unaCuentaSeDesactivaYSeVuelveAActivar() throws Exception {
        String admin = tokenAdmin();
        String correo = correoUnico("coordinador");
        String id = crearCuenta(admin, correo, "COORDINADOR", ",\"codigoCarrera\":\"SIS\"");
        String token = token(correo, CLAVE);

        mockMvc.perform(con(post("/api/usuarios/" + id + "/desactivar"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habilitada").value(false));
        login(correo, CLAVE)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detalles[0]")
                        .value("Tu cuenta está desactivada. Pide al administrador que la active."));
        mockMvc.perform(con(get("/api/carreras"), token)).andExpect(status().isUnauthorized());

        mockMvc.perform(con(post("/api/usuarios/" + id + "/activar"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.habilitada").value(true));
        login(correo, CLAVE).andExpect(status().isOk());
        mockMvc.perform(con(get("/api/carreras"), token)).andExpect(status().isOk());
    }

    @Test
    void noSeQuedaElSistemaSinAdministradoresHabilitados() throws Exception {
        String admin = tokenAdmin();
        String idAdmin = idAdminSembrado(admin);
        String idSegundo = crearCuenta(admin, correoUnico("segundo-admin"), "ADMINISTRADOR", "");
        try {
            // Con dos administradores habilitados, el primero puede desactivar al segundo.
            mockMvc.perform(con(post("/api/usuarios/" + idSegundo + "/desactivar"), admin))
                    .andExpect(status().isOk());

            // Ahora el sembrado es el único habilitado: no se le puede quitar el rol.
            mockMvc.perform(con(put("/api/usuarios/" + idAdmin), admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nombreCompleto\":\"Admin Sistema\",\"correo\":\"admin@uam.edu.ni\","
                                    + "\"password\":\"" + CLAVE + "\",\"rol\":\"COORDINADOR\",\"codigoCarrera\":\"SIS\"}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$[0].codigo").value("ULTIMO_ADMINISTRADOR"));
            mockMvc.perform(con(get("/api/usuarios/" + idAdmin), admin))
                    .andExpect(jsonPath("$.rol").value("ADMINISTRADOR"));
        } finally {
            mockMvc.perform(con(post("/api/usuarios/" + idSegundo + "/activar"), admin))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void alEditarSinContrasenaSeConservaLaAnterior() throws Exception {
        String admin = tokenAdmin();
        String correo = correoUnico("editable");
        String id = crearCuenta(admin, correo, "COORDINADOR", ",\"codigoCarrera\":\"SIS\"");

        mockMvc.perform(con(put("/api/usuarios/" + id), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreCompleto\":\"Nombre nuevo\",\"correo\":\"" + correo
                                + "\",\"rol\":\"COORDINADOR\",\"codigoCarrera\":\"IND\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreCompleto").value("Nombre nuevo"))
                .andExpect(jsonPath("$.codigoCarrera").value("IND"));
        login(correo, CLAVE).andExpect(status().isOk());
    }

    @Test
    void alCrearUnaCuentaLaContrasenaEsObligatoria() throws Exception {
        mockMvc.perform(con(post("/api/usuarios"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreCompleto\":\"Sin clave\",\"correo\":\"" + correoUnico("sin-clave")
                                + "\",\"rol\":\"COORDINADOR\",\"codigoCarrera\":\"SIS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("La contraseña inicial es obligatoria."));
    }

    @Test
    void soloElAdministradorAdministraCuentas() throws Exception {
        String id = crearCuenta(tokenAdmin(), correoUnico("ajena"), "COORDINADOR", ",\"codigoCarrera\":\"IND\"");

        for (String token : List.of(sesionCoordinador("SIS"), sesionDecano(idFia()))) {
            mockMvc.perform(con(get("/api/usuarios"), token)).andExpect(status().isForbidden());
            mockMvc.perform(con(post("/api/usuarios/" + id + "/desactivar"), token)).andExpect(status().isForbidden());
            mockMvc.perform(con(post("/api/usuarios/" + id + "/activar"), token)).andExpect(status().isForbidden());
        }
    }

    private ResultActions login(String correo, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\",\"password\":\"" + password + "\"}"));
    }

    private String crearCuenta(String admin, String correo, String rol, String ambitoJson) throws Exception {
        String respuesta = mockMvc.perform(con(post("/api/usuarios"), admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreCompleto\":\"Cuenta de prueba\",\"correo\":\"" + correo + "\","
                                + "\"password\":\"" + CLAVE + "\",\"rol\":\"" + rol + "\"" + ambitoJson + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.id");
    }

    private String idAdminSembrado(String admin) throws Exception {
        String usuarios = mockMvc.perform(con(get("/api/usuarios"), admin))
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(usuarios, "$[?(@.correo == 'admin@uam.edu.ni')].id");
        return ids.get(0);
    }

    private static String correoUnico(String prefijo) {
        return prefijo + "-" + UUID.randomUUID() + "@uam.edu.ni";
    }
}
