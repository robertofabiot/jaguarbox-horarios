package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.entity.Salon;
import org.uam.sistemahorarios.enums.DiaSemana;
import org.uam.sistemahorarios.service.SalonService;

@RestController
@RequestMapping("/api/salones")
@RequiredArgsConstructor
public class SalonController {
    private final SalonService salonService;

    @GetMapping
    public List<Salon> listar() {
        return salonService.listar();
    }

    /** Los salones sin ocupante en ese período, día y horario. */
    @GetMapping("/libres")
    public List<Salon> libres(@RequestParam UUID periodoId,
                              @RequestParam DiaSemana dia,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime horaInicio,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime horaFin) {
        return salonService.libres(periodoId, dia, horaInicio, horaFin);
    }

    @GetMapping("/{id}")
    public Salon obtener(@PathVariable UUID id) {
        return salonService.obtener(id);
    }

    @PostMapping
    public Salon crear(@Valid @RequestBody Salon request) {
        return salonService.crear(request);
    }

    @PutMapping("/{id}")
    public Salon actualizar(@PathVariable UUID id, @Valid @RequestBody Salon request) {
        return salonService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        salonService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
