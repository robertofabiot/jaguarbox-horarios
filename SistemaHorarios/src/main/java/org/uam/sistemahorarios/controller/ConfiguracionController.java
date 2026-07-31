package org.uam.sistemahorarios.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.entity.Configuracion;
import org.uam.sistemahorarios.service.ConfiguracionService;

import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/configuracion")
@RequiredArgsConstructor
public class ConfiguracionController {

    private final ConfiguracionService configuracionService;

    @GetMapping
    public Configuracion obtener() {
        return configuracionService.obtenerConfiguracion();
    }

    @PutMapping
    public Configuracion actualizar(@RequestBody Configuracion request) {
        return configuracionService.actualizarConfiguracion(request);
    }
}
