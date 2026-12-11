package org.uam.sistemahorarios.service;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.MateriaRepository;

/**
 * Catálogo único de materias. Cada carrera vincula las de su plan; una materia que llevan varias
 * carreras es un solo registro.
 */
@Service
@RequiredArgsConstructor
public class MateriaService {
    private final MateriaRepository materiaRepository;
    private final CarreraRepository carreraRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final AccesoService accesoService;

    @Transactional(readOnly = true)
    public List<Materia> listar(Integer nivelAcademico, UUID carreraId) {
        if (carreraId != null) {
            return materiaRepository.findDistinctByCarrerasIdOrderByNombreAsc(carreraId);
        }
        if (nivelAcademico != null) {
            return materiaRepository.findByNivelAcademicoOrderByNombreAsc(nivelAcademico);
        }
        return materiaRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Materia obtener(UUID id) {
        return materiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Materia no encontrada: " + id));
    }

    @Transactional
    public Materia crear(Materia request) {
        request.setCarreras(new HashSet<>());
        return materiaRepository.save(request);
    }

    @Transactional
    public Materia actualizar(UUID id, Materia request) {
        Materia entity = obtener(id);
        accesoService.exigirEditar(entity);
        entity.setCodigo(request.getCodigo());
        entity.setNombre(request.getNombre());
        entity.setHorasSemanales(request.getHorasSemanales());
        entity.setHorasTotales(request.getHorasTotales());
        entity.setModalidadTentativa(request.getModalidadTentativa());
        entity.setEsIntocable(request.getEsIntocable());
        entity.setNivelAcademico(request.getNivelAcademico());
        return materiaRepository.save(entity);
    }

    @Transactional
    public void eliminar(UUID id) {
        Materia entity = obtener(id);
        accesoService.exigirEditar(entity);
        long clases = claseProgramadaRepository.countByMateriaId(id);
        if (clases > 0) {
            throw ReglaHorarioException.enUso("MATERIA_CON_CLASES", "La materia " + entity.getNombre(), clases);
        }
        materiaRepository.delete(entity);
    }

    @Transactional(readOnly = true)
    public List<Carrera> plan(UUID id) {
        return ordenado(obtener(id).getCarreras());
    }

    /**
     * Cambia los semestres de carrera en cuyo plan va la materia. El administrador fija la lista
     * completa. El coordinador solo agrega o quita semestres de su carrera: los de otras carreras
     * se conservan.
     */
    @Transactional
    public List<Carrera> asignarPlan(UUID id, List<UUID> carreraIds) {
        Materia materia = obtener(id);
        Set<Carrera> pedidas = new HashSet<>();
        for (UUID carreraId : carreraIds) {
            pedidas.add(carreraRepository.findById(carreraId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Carrera no encontrada: " + carreraId)));
        }
        accesoService.usuario()
                .filter(usuario -> usuario.getRol() == Rol.COORDINADOR)
                .ifPresent(coordinador -> {
                    for (Carrera carrera : pedidas) {
                        if (!AccesoService.esDeSuCarrera(coordinador, carrera)) {
                            throw new AccessDeniedException("Solo puedes vincular la materia al plan de tu carrera.");
                        }
                    }
                    materia.getCarreras().stream()
                            .filter(carrera -> !AccesoService.esDeSuCarrera(coordinador, carrera))
                            .forEach(pedidas::add);
                });
        materia.getCarreras().clear();
        materia.getCarreras().addAll(pedidas);
        materiaRepository.save(materia);
        return ordenado(materia.getCarreras());
    }

    private static List<Carrera> ordenado(Set<Carrera> carreras) {
        return carreras.stream()
                .sorted(Comparator.comparing(Carrera::getCodigo).thenComparing(Carrera::getSemestre))
                .toList();
    }
}
