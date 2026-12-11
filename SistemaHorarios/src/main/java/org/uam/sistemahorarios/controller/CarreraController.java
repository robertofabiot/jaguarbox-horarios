package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Facultad;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
import org.uam.sistemahorarios.repository.FacultadRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;
import org.uam.sistemahorarios.service.AccesoService;
import org.uam.sistemahorarios.service.ConfiguracionService;
import org.uam.sistemahorarios.service.HorarioVersionService;
import org.uam.sistemahorarios.service.UsuarioActualService;

@RestController
@RequestMapping("/api/carreras")
@RequiredArgsConstructor
public class CarreraController {
    private final CarreraRepository repository;
    private final FacultadRepository facultadRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final AccesoService accesoService;
    private final HorarioVersionRepository horarioVersionRepository;
    private final ExportacionRepository exportacionRepository;
    private final HorarioVersionService horarioVersionService;
    private final ConfiguracionService configuracionService;
    private final UsuarioActualService usuarioActualService;
    private final UsuarioRepository usuarioRepository;

    @GetMapping
    public List<Carrera> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Carrera obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Carrera no encontrada: " + id));
    }

    @PostMapping
    @Transactional
    public Carrera crear(@Valid @RequestBody Carrera request) {
        accesoService.exigirEditarSemestresDe(request.getCodigo());
        Facultad facultad = facultad(request);
        if (facultad == null) {
            // Un semestre nuevo hereda la facultad de los demás semestres de la carrera.
            facultad = repository.findByCodigoIgnoreCase(request.getCodigo()).stream()
                    .map(Carrera::getFacultad)
                    .filter(java.util.Objects::nonNull)
                    .findFirst()
                    .orElse(null);
        }
        request.setFacultad(facultad);
        // Crear nunca reemplaza: con el id de otra carrera, save la sobrescribiría.
        request.setId(null);
        Carrera guardada = repository.save(request);
        crearSuVersionEnElPeriodoActivo(guardada);
        return guardada;
    }

    @PutMapping("/{id}")
    public Carrera actualizar(@PathVariable UUID id, @Valid @RequestBody Carrera request) {
        Carrera entity = obtener(id);
        accesoService.exigirEditarSemestresDe(entity.getCodigo());
        accesoService.exigirEditarSemestresDe(request.getCodigo());
        entity.setNombre(request.getNombre());
        entity.setDescripcion(request.getDescripcion());
        entity.setCodigo(request.getCodigo());
        entity.setSemestre(request.getSemestre());
        if (request.getFacultad() != null) {
            entity.setFacultad(facultad(request));
        }
        return repository.save(entity);
    }

    /** Borra la carrera-semestre junto con sus versiones, que para entonces ya no tienen clases. */
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        Carrera entity = obtener(id);
        accesoService.exigirEditarSemestresDe(entity.getCodigo());
        long clases = claseProgramadaRepository.countByCarrerasId(id);
        if (clases > 0) {
            throw ReglaHorarioException.enUso("CARRERA_CON_CLASES",
                    "El semestre " + entity.getSemestre() + " de " + entity.getNombre(), clases);
        }
        List<HorarioVersion> versiones = horarioVersionRepository.findByCarreraId(id);
        if (versiones.stream().anyMatch(version -> exportacionRepository.existsByHorarioVersionId(version.getId()))) {
            throw new ReglaHorarioException(List.of(ValidacionMensaje.error("CARRERA_CON_EXPORTACIONES",
                    entity.descripcionCorta() + " tiene versiones exportadas y no se puede borrar.")));
        }
        horarioVersionRepository.deleteAll(versiones);
        repository.delete(entity);
        return ResponseEntity.noContent().build();
    }

    /** Sin período activo, o sin nadie a cuyo nombre registrarla, la carrera queda sin versión. */
    private void crearSuVersionEnElPeriodoActivo(Carrera carrera) {
        PeriodoAcademico activo = configuracionService.obtenerConfiguracion().getPeriodoActivo();
        if (activo == null) {
            return;
        }
        usuarioActualService.obtener()
                .flatMap(usuario -> usuarioRepository.findById(usuario.getId()))
                .or(() -> usuarioRepository.findFirstByRolOrderByFechaCreacionAsc(Rol.ADMINISTRADOR))
                .ifPresent((Usuario creador) -> horarioVersionService.crearVersionInicial(activo, carrera, creador));
    }

    private Facultad facultad(Carrera request) {
        if (request.getFacultad() == null || request.getFacultad().getId() == null) {
            return null;
        }
        UUID facultadId = request.getFacultad().getId();
        return facultadRepository.findById(facultadId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Facultad no encontrada: " + facultadId));
    }
}
