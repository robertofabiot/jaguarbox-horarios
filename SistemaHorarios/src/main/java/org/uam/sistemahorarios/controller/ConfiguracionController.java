package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.dto.ConfiguracionRequest;
import org.uam.sistemahorarios.dto.PeriodoActivoRequest;
import org.uam.sistemahorarios.entity.Configuracion;
import org.uam.sistemahorarios.service.ConfiguracionService;
import org.uam.sistemahorarios.service.ReferenciaService;

@RestController
@RequestMapping("/api/configuracion")
@RequiredArgsConstructor
public class ConfiguracionController {

    private final ConfiguracionService configuracionService;
    private final ReferenciaService referenciaService;

    @GetMapping
    public Configuracion obtener() {
        return configuracionService.obtenerConfiguracion();
    }

    @PutMapping
    public Configuracion actualizar(@Valid @RequestBody ConfiguracionRequest request) {
        return configuracionService.actualizarConfiguracion(request);
    }

    @PutMapping("/periodo-activo")
    public Configuracion elegirPeriodoActivo(@Valid @RequestBody PeriodoActivoRequest request) {
        return configuracionService.elegirPeriodoActivo(referenciaService.uuid(request.periodoAcademicoId()));
    }
}
