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
import org.uam.sistemahorarios.dto.PlanDeBorrado;
import org.uam.sistemahorarios.dto.PlanMateriaRequest;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.service.BorradoService;
import org.uam.sistemahorarios.service.MateriaService;

@RestController
@RequestMapping("/api/materias")
@RequiredArgsConstructor
public class MateriaController {
    private final MateriaService materiaService;
    private final BorradoService borradoService;

    /**
     * Con carreraId devuelve las materias del plan de ese semestre de carrera.
     */
    @GetMapping
    public List<Materia> listar(@RequestParam(required = false) Integer nivelAcademico,
                                @RequestParam(required = false) UUID carreraId) {
        return materiaService.listar(nivelAcademico, carreraId);
    }

    @GetMapping("/{id}")
    public Materia obtener(@PathVariable UUID id) {
        return materiaService.obtener(id);
    }

    @PostMapping
    public Materia crear(@Valid @RequestBody Materia request) {
        return materiaService.crear(request);
    }

    @PutMapping("/{id}")
    public Materia actualizar(@PathVariable UUID id, @Valid @RequestBody Materia request) {
        return materiaService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        borradoService.eliminarMateria(id);
        return ResponseEntity.noContent().build();
    }

    /** Qué se borraría con la materia y qué lo impide: responde 200 también cuando algo lo impide. */
    @GetMapping("/{id}/borrado")
    public PlanDeBorrado planDeBorrado(@PathVariable UUID id) {
        return borradoService.planMateria(id);
    }

    /**
     * Semestres de carrera en cuyo plan va la materia.
     */
    @GetMapping("/{id}/carreras")
    public List<Carrera> plan(@PathVariable UUID id) {
        return materiaService.plan(id);
    }

    @PutMapping("/{id}/carreras")
    public List<Carrera> asignarPlan(@PathVariable UUID id, @Valid @RequestBody PlanMateriaRequest request) {
        return materiaService.asignarPlan(id, request.carreraIds());
    }
}
