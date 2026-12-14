package org.uam.sistemahorarios.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;

/**
 * La versión vigente de una carrera-semestre en un período es la de número más alto. Una clase
 * compartida vive solo en la versión de su carrera dueña, y las demás la ven como está en la vigente.
 */
@Service
@RequiredArgsConstructor
public class VersionesVigentes {
    private final HorarioVersionRepository horarioVersionRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;

    public Optional<HorarioVersion> vigente(UUID periodoId, UUID carreraId) {
        return horarioVersionRepository.findFirstByPeriodoAcademicoIdAndCarreraIdOrderByNumeroVersionDesc(periodoId, carreraId);
    }

    public boolean esVigente(HorarioVersion version) {
        return vigente(version.getPeriodoAcademico().getId(), version.getCarrera().getId())
                .map(vigente -> vigente.getId().equals(version.getId()))
                .orElse(false);
    }

    /** Las clases de otras carreras que esta toma, tal como están en la versión vigente de su dueña. */
    public List<ClaseProgramada> compartidasQueVe(UUID periodoId, UUID carreraId) {
        return soloVigentes(claseProgramadaRepository.compartidasConCarrera(carreraId, periodoId));
    }

    /**
     * Lo que ve una carrera-semestre: las clases de la versión y las compartidas de otras carreras.
     * Con {@code version} nula se usa la vigente.
     */
    public List<ClaseProgramada> clasesQueVe(UUID periodoId, UUID carreraId, HorarioVersion version) {
        HorarioVersion propia = version != null ? version : vigente(periodoId, carreraId).orElse(null);
        List<ClaseProgramada> clases = new ArrayList<>();
        if (propia != null) {
            clases.addAll(claseProgramadaRepository.findDistinctByHorarioVersionId(propia.getId()));
        }
        clases.addAll(compartidasQueVe(periodoId, carreraId));
        return clases;
    }

    /** Las clases del docente en las versiones vigentes de todas las carreras menos una. */
    public List<ClaseProgramada> clasesVigentesDeOtrasCarreras(UUID periodoId, UUID carreraIdExcluida, UUID docenteId) {
        return soloVigentes(claseProgramadaRepository.delDocenteEnPeriodo(docenteId, periodoId).stream()
                .filter(clase -> !clase.getHorarioVersion().getCarrera().getId().equals(carreraIdExcluida))
                .toList());
    }

    /** Consulta la vigente una sola vez por carrera dueña. Todas las clases son del mismo período. */
    private List<ClaseProgramada> soloVigentes(List<ClaseProgramada> clases) {
        Map<UUID, Optional<UUID>> vigentePorDuena = new HashMap<>();
        return clases.stream()
                .filter(clase -> {
                    HorarioVersion version = clase.getHorarioVersion();
                    return vigentePorDuena.computeIfAbsent(version.getCarrera().getId(), duena ->
                                    vigente(version.getPeriodoAcademico().getId(), duena).map(HorarioVersion::getId))
                            .filter(version.getId()::equals)
                            .isPresent();
                })
                .toList();
    }
}
