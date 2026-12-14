package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
import org.uam.sistemahorarios.dto.CambioEstadoVersionRequest;
import org.uam.sistemahorarios.dto.HorarioVersionRequest;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.service.HorarioVersionService;

@RestController
@RequestMapping("/api/horario-versiones")
@RequiredArgsConstructor
public class HorarioVersionController {
    private final HorarioVersionService horarioVersionService;

    @GetMapping
    public List<HorarioVersion> listar(
            @RequestParam(required = false) UUID periodoId,
            @RequestParam(required = false) UUID carreraId
    ) {
        return horarioVersionService.listar(periodoId, carreraId);
    }

    @GetMapping("/{id}")
    public HorarioVersion obtener(@PathVariable UUID id) {
        return horarioVersionService.obtener(id);
    }

    @PostMapping
    public HorarioVersion crear(@Valid @RequestBody HorarioVersionRequest request) {
        return horarioVersionService.crear(request);
    }

    @PutMapping("/{id}")
    public HorarioVersion actualizar(@PathVariable UUID id, @Valid @RequestBody HorarioVersionRequest request) {
        return horarioVersionService.actualizar(id, request);
    }

    @PostMapping("/{id}/cerrar")
    public HorarioVersion cerrar(@PathVariable UUID id) {
        return horarioVersionService.cerrar(id);
    }

    /** Pasa la versión a otro estado. Responde 409 si el orden de los estados no lo permite. */
    @PostMapping("/{id}/estado")
    public HorarioVersion cambiarEstado(@PathVariable UUID id, @Valid @RequestBody CambioEstadoVersionRequest request) {
        return horarioVersionService.cambiarEstado(id, request.estado());
    }

    @PostMapping("/{id}/duplicar")
    public HorarioVersion duplicar(@PathVariable UUID id, @RequestParam(required = false) String observaciones) {
        return horarioVersionService.duplicar(id, observaciones);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        horarioVersionService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
