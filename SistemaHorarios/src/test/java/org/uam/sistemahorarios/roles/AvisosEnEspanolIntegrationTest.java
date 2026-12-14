package org.uam.sistemahorarios.roles;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Los avisos de datos que faltan o no cumplen las reglas llegan en español, con el nombre del campo
 * como lo ve quien usa la app.
 */
class AvisosEnEspanolIntegrationTest extends PruebaConSesion {

    @Test
    void losCamposVaciosSeNombranEnEspanol() throws Exception {
        mockMvc.perform(con(post("/api/salones"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles", containsInAnyOrder(
                        "Falta el código.", "Falta el edificio.", "Falta la capacidad.", "Falta el tipo.")));
    }

    @Test
    void losLimitesDicenCuantoAdmiteElCampo() throws Exception {
        mockMvc.perform(con(post("/api/salones"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"" + "X".repeat(21) + "\",\"edificio\":\"A\",\"capacidad\":0,"
                                + "\"tipo\":\"AULA_NORMAL\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles", containsInAnyOrder(
                        "El código admite hasta 20 caracteres.", "La capacidad debe ser 1 o más.")));
    }

    @Test
    void losCamposDeLasSesionesTambienSeNombran() throws Exception {
        mockMvc.perform(con(post("/api/clases-programadas"), sesionCoordinador("SIS"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sesiones\":[{},{}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles", hasItems(
                        "Falta la versión del horario.", "Falta la materia.", "Faltan las carreras.", "Falta la modalidad.",
                        "Falta el día.", "Falta la hora de inicio.", "Falta la hora de fin.")))
                // Cada aviso sale una vez aunque falle en varias sesiones.
                .andExpect(jsonPath("$.detalles[?(@ == 'Falta el día.')]", hasSize(1)));
    }

    @Test
    void unDatoConFormatoEquivocadoSeExplica() throws Exception {
        mockMvc.perform(con(post("/api/salones"), tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"Z-1\",\"edificio\":\"A\",\"capacidad\":10,\"tipo\":\"PISCINA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]")
                        .value("Algún dato no tiene el formato esperado. Revisa los campos e intenta de nuevo."));
        mockMvc.perform(con(get("/api/salones/no-es-un-id"), tokenAdmin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles[0]").value("El valor del identificador no es válido."));
    }

    @Test
    void elIngresoFallidoSeExplicaEnEspanol() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"nadie@uam.edu.ni\",\"password\":\"otra-clave\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detalles[0]").value("El correo o la contraseña no son correctos."));
    }
}
