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
import org.uam.sistemahorarios.dto.ClaseProgramadaRequest;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.service.ClaseProgramadaService;

@RestController
@RequestMapping("/api/clases-programadas")
@RequiredArgsConstructor
public class ClaseProgramadaController {
    private final ClaseProgramadaService claseProgramadaService;

    @GetMapping
    public List<ClaseProgramada> listar(
            @RequestParam(required = false) UUID horarioVersionId,
            @RequestParam(required = false) Integer numeroGrupo
    ) {
        return claseProgramadaService.listar(horarioVersionId, numeroGrupo);
    }

    @GetMapping("/{id}")
    public ClaseProgramada obtener(@PathVariable UUID id) {
        return claseProgramadaService.obtener(id);
    }

    @PostMapping("/validar")
    public ValidacionResultado validar(@Valid @RequestBody ClaseProgramadaRequest request) {
        return claseProgramadaService.validar(request, null);
    }

    @PostMapping
    public ClaseProgramada crear(@Valid @RequestBody ClaseProgramadaRequest request) {
        return claseProgramadaService.crear(request);
    }

    @PutMapping("/{id}/validar")
    public ValidacionResultado validarActualizacion(@PathVariable UUID id, @Valid @RequestBody ClaseProgramadaRequest request) {
        return claseProgramadaService.validar(request, id);
    }

    @PutMapping("/{id}")
    public ClaseProgramada actualizar(@PathVariable UUID id, @Valid @RequestBody ClaseProgramadaRequest request) {
        return claseProgramadaService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        claseProgramadaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
