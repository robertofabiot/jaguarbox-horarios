package org.uam.sistemahorarios.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.PlanDeBorrado;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.OfertaExterna;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.MateriaRepository;
import org.uam.sistemahorarios.repository.OfertaExternaRepository;

/**
 * Borra una materia o una carrera-semestre junto con sus clases, todo o nada: el plan de borrado
 * se arma una sola vez y, si algo lo impide, no se toca nada y se responde 409 con un mensaje por
 * cada impedimento. Si no, todo se borra en la misma transacción.
 *
 * <p>Las clases se juzgan con las mismas reglas que para borrar una clase suelta: solo las borra
 * el coordinador de su carrera dueña, y solo si su versión está en borrador. Así el administrador,
 * que no edita clases, no puede borrar una materia o una carrera que las tiene.
 */
@Service
@RequiredArgsConstructor
public class BorradoService {
    private final MateriaRepository materiaRepository;
    private final CarreraRepository carreraRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final OfertaExternaRepository ofertaExternaRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final ExportacionRepository exportacionRepository;
    private final AccesoService accesoService;

    @Transactional(readOnly = true)
    public PlanDeBorrado planMateria(UUID id) {
        return planDe(materiaConPermiso(id));
    }

    @Transactional
    public void eliminarMateria(UUID id) {
        Materia materia = materiaConPermiso(id);
        PlanDeBorrado plan = planDe(materia);
        if (!plan.impedimentos().isEmpty()) {
            throw new ReglaHorarioException(plan.impedimentos());
        }
        claseProgramadaRepository.findDistinctByMateriaId(id).forEach(claseProgramadaRepository::delete);
        materiaRepository.delete(materia);
    }

    @Transactional(readOnly = true)
    public PlanDeBorrado planCarrera(UUID id) {
        return planDe(carreraConPermiso(id));
    }

    @Transactional
    public void eliminarCarrera(UUID id) {
        Carrera carrera = carreraConPermiso(id);
        PlanDeBorrado plan = planDe(carrera);
        if (!plan.impedimentos().isEmpty()) {
            throw new ReglaHorarioException(plan.impedimentos());
        }
        for (ClaseProgramada clase : claseProgramadaRepository.findDistinctByCarrerasId(id)) {
            if (esDeLaCarrera(clase, id)) {
                claseProgramadaRepository.delete(clase);
            } else {
                clase.getCarreras().removeIf(otra -> otra.getId().equals(id));
            }
        }
        ofertaExternaRepository.deleteAll(ofertaExternaRepository.findByCarreraId(id));
        for (Materia materia : materiaRepository.findDistinctByCarrerasId(id)) {
            materia.getCarreras().removeIf(otra -> otra.getId().equals(id));
        }
        horarioVersionRepository.deleteAll(horarioVersionRepository.findByCarreraId(id));
        carreraRepository.delete(carrera);
    }

    private Materia materiaConPermiso(UUID id) {
        Materia materia = materiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Materia no encontrada: " + id));
        accesoService.exigirEditar(materia);
        return materia;
    }

    private Carrera carreraConPermiso(UUID id) {
        Carrera carrera = carreraRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Carrera no encontrada: " + id));
        accesoService.exigirEditarSemestresDe(carrera.getCodigo());
        return carrera;
    }

    private PlanDeBorrado planDe(Materia materia) {
        List<ClaseProgramada> clases = claseProgramadaRepository.findDistinctByMateriaId(materia.getId());
        return new PlanDeBorrado(queSeBorran(clases), List.of(), List.of(), impedimentosDeLasQueSeBorran(clases));
    }

    private PlanDeBorrado planDe(Carrera carrera) {
        List<ClaseProgramada> suyas = new ArrayList<>();
        List<ClaseProgramada> compartidas = new ArrayList<>();
        for (ClaseProgramada clase : claseProgramadaRepository.findDistinctByCarrerasId(carrera.getId())) {
            (esDeLaCarrera(clase, carrera.getId()) ? suyas : compartidas).add(clase);
        }
        List<ValidacionMensaje> impedimentos = new ArrayList<>();
        boolean conExportaciones = horarioVersionRepository.findByCarreraId(carrera.getId()).stream()
                .anyMatch(version -> exportacionRepository.existsByHorarioVersionId(version.getId()));
        if (conExportaciones) {
            impedimentos.add(ValidacionMensaje.error("CARRERA_CON_EXPORTACIONES",
                    carrera.descripcionCorta() + " tiene versiones exportadas y no se puede borrar."));
        }
        impedimentos.addAll(impedimentosDeLasQueSeBorran(suyas));
        for (ClaseProgramada clase : ordenadas(compartidas)) {
            versionCerrada(clase).ifPresent(impedimentos::add);
        }
        List<String> externas = ofertaExternaRepository.findByCarreraId(carrera.getId()).stream()
                .map(BorradoService::describir)
                .sorted()
                .toList();
        return new PlanDeBorrado(queSeBorran(suyas), descripciones(compartidas), externas, impedimentos);
    }

    private List<ValidacionMensaje> impedimentosDeLasQueSeBorran(List<ClaseProgramada> clases) {
        List<ValidacionMensaje> impedimentos = new ArrayList<>();
        for (ClaseProgramada clase : ordenadas(clases)) {
            if (!accesoService.puedeEditar(clase)) {
                Carrera duena = clase.getHorarioVersion().getCarrera();
                impedimentos.add(ValidacionMensaje.error("CLASE_DE_OTRA_CARRERA",
                        describir(clase) + ": solo la puede borrar el coordinador de " + duena.getNombre() + "."));
            } else {
                versionCerrada(clase).ifPresent(impedimentos::add);
            }
        }
        return impedimentos;
    }

    private Optional<ValidacionMensaje> versionCerrada(ClaseProgramada clase) {
        HorarioVersion version = clase.getHorarioVersion();
        if (version.isEditable()) {
            return Optional.empty();
        }
        return Optional.of(ValidacionMensaje.error("CLASE_EN_VERSION_CERRADA",
                describir(clase) + ": la versión está " + version.getEstado().getFrase() + " y conserva sus clases."));
    }

    private static boolean esDeLaCarrera(ClaseProgramada clase, UUID carreraId) {
        return clase.getHorarioVersion().getCarrera().getId().equals(carreraId);
    }

    private static List<ClaseProgramada> ordenadas(List<ClaseProgramada> clases) {
        return clases.stream().sorted(Comparator.comparing(BorradoService::describir)).toList();
    }

    private static List<String> descripciones(List<ClaseProgramada> clases) {
        return clases.stream().map(BorradoService::describir).sorted().toList();
    }

    /**
     * Una clase compartida que se borra también desaparece del horario de las carreras que la
     * toman: la confirmación lo dice.
     */
    private static List<String> queSeBorran(List<ClaseProgramada> clases) {
        return clases.stream().map(BorradoService::describirConQuienMasLaVe).sorted().toList();
    }

    private static String describirConQuienMasLaVe(ClaseProgramada clase) {
        UUID duena = clase.getHorarioVersion().getCarrera().getId();
        List<String> otras = clase.getCarreras().stream()
                .filter(carrera -> !carrera.getId().equals(duena))
                .map(Carrera::descripcionCorta)
                .sorted()
                .toList();
        if (otras.isEmpty()) {
            return describir(clase);
        }
        String cuales = otras.size() == 1
                ? otras.get(0)
                : String.join(", ", otras.subList(0, otras.size() - 1)) + " y " + otras.get(otras.size() - 1);
        return describir(clase) + " · también la " + (otras.size() == 1 ? "ve " : "ven ") + cuales;
    }

    private static String describir(ClaseProgramada clase) {
        HorarioVersion version = clase.getHorarioVersion();
        return clase.getMateria().getNombre() + ", grupo " + clase.getNumeroGrupo()
                + " · " + version.getCarrera().descripcionCorta()
                + " · versión " + version.getNumeroVersion()
                + " · " + version.getPeriodoAcademico().getNombre();
    }

    private static String describir(OfertaExterna oferta) {
        return oferta.getMateria() + " · " + oferta.getPeriodoAcademico().getNombre();
    }
}
