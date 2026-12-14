package org.uam.sistemahorarios.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.DocentePeriodo;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.repository.DocentePeriodoRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;

/**
 * Qué docentes están disponibles en cada período, aparte del borrado lógico: un docente puede estar
 * en un semestre y no en otro sin perder sus datos ni sus clases viejas.
 *
 * <p>Mientras un período no tiene lista importada, todos los docentes están disponibles en él. Con
 * lista, solo lo están los que tienen una fila en {@code docentes_periodo}.
 */
@Service
@RequiredArgsConstructor
public class DocentesDelPeriodo {
    private final DocentePeriodoRepository docentePeriodoRepository;
    private final DocenteRepository docenteRepository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final ConfiguracionService configuracionService;
    private final ReferenciaService referenciaService;

    public boolean disponible(Docente docente, PeriodoAcademico periodo) {
        return !periodo.isListaDocentesImportada()
                || docentePeriodoRepository.existsByDocenteIdAndPeriodoAcademicoId(docente.getId(), periodo.getId());
    }

    public List<Docente> disponibles(PeriodoAcademico periodo) {
        List<Docente> todos = docenteRepository.findAllByOrderByApellidosAscNombresAsc();
        if (!periodo.isListaDocentesImportada()) {
            return todos;
        }
        Set<UUID> ids = docentePeriodoRepository.idsDeDocentesDelPeriodo(periodo.getId());
        return todos.stream().filter(docente -> ids.contains(docente.getId())).toList();
    }

    /** El período indicado o, si no se indica, el activo. Sin ninguno devuelve null. */
    @Transactional(readOnly = true)
    public PeriodoAcademico periodoOActivo(UUID periodoId) {
        return periodoId != null ? periodo(periodoId) : configuracionService.obtenerConfiguracion().getPeriodoActivo();
    }

    public PeriodoAcademico periodo(UUID periodoId) {
        return referenciaService.obtener(periodoAcademicoRepository, periodoId.toString(), "PeriodoAcademico");
    }

    /**
     * Marca a un docente disponible o no disponible en un período. Sacar a alguien de un período sin
     * lista crea la lista con todos los demás, para que ellos sigan disponibles.
     */
    @Transactional
    public void marcar(UUID periodoId, UUID docenteId, boolean disponible) {
        PeriodoAcademico periodo = periodo(periodoId);
        Docente docente = referenciaService.obtener(docenteRepository, docenteId.toString(), "Docente");
        if (!periodo.isListaDocentesImportada()) {
            if (disponible) {
                return;
            }
            List<Docente> demas = docenteRepository.findAll().stream()
                    .filter(otro -> !otro.getId().equals(docente.getId()))
                    .toList();
            reemplazarLista(periodo, demas);
            return;
        }
        if (disponible) {
            agregar(docente, periodo);
        } else {
            docentePeriodoRepository.borrar(docente.getId(), periodo.getId());
        }
    }

    /** Agrega a un docente a un período con lista. Sin lista ya está disponible: no hace nada. */
    @Transactional
    public void agregar(Docente docente, PeriodoAcademico periodo) {
        if (periodo.isListaDocentesImportada()
                && !docentePeriodoRepository.existsByDocenteIdAndPeriodoAcademicoId(docente.getId(), periodo.getId())) {
            docentePeriodoRepository.save(fila(docente, periodo));
        }
    }

    /** Cada importación reemplaza la lista anterior por completo. */
    @Transactional
    public void reemplazarLista(PeriodoAcademico periodo, Collection<Docente> docentes) {
        docentePeriodoRepository.borrarDelPeriodo(periodo.getId());
        docentePeriodoRepository.saveAll(docentes.stream().map(docente -> fila(docente, periodo)).toList());
        periodo.setListaDocentesImportada(true);
        periodoAcademicoRepository.save(periodo);
    }

    private static DocentePeriodo fila(Docente docente, PeriodoAcademico periodo) {
        DocentePeriodo fila = new DocentePeriodo();
        fila.setDocente(docente);
        fila.setPeriodoAcademico(periodo);
        return fila;
    }
}
