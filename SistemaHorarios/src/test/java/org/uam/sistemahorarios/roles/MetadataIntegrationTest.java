package org.uam.sistemahorarios.roles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class MetadataIntegrationTest extends PruebaConSesion {

    @Test
    void losEnumsSalenConSuEtiqueta() throws Exception {
        String coordinador = sesionCoordinador("SIS");

        mockMvc.perform(con(get("/api/metadata/enums"), coordinador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadosClase.length()").value(5))
                .andExpect(jsonPath("$.estadosClase[4].valor").value("RECHAZADO"))
                .andExpect(jsonPath("$.modalidades[2].etiqueta").value("Híbrida"))
                .andExpect(jsonPath("$.diasSemana.length()").value(6))
                .andExpect(jsonPath("$.diasSemana[2].etiqueta").value("Miércoles"));
    }

    @Test
    void sinSesionNoSeLeen() throws Exception {
        mockMvc.perform(get("/api/metadata/enums")).andExpect(status().isUnauthorized());
    }
}
