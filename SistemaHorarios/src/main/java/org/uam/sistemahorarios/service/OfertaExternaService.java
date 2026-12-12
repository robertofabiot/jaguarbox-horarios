package org.uam.sistemahorarios.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.GrupoExternoRequest;
import org.uam.sistemahorarios.dto.OfertaExternaRequest;
import org.uam.sistemahorarios.dto.SesionClaseRequest;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.GrupoExterno;
import org.uam.sistemahorarios.entity.OfertaExterna;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionExterna;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.OfertaExternaRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;

/** Las materias externas de una carrera-semestre en un período. Solo las edita su coordinador. */
@Service
@RequiredArgsConstructor
@Transactional
public class OfertaExternaService {
    private final OfertaExternaRepository repository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final CarreraRepository carreraRepository;
    private final ReferenciaService referenciaService;
    private final AccesoService accesoService;

    @Transactional(readOnly = true)
    public List<OfertaExterna> listar(UUID periodoId, UUID carreraId) {
        Carrera carrera = referenciaService.obtener(carreraRepository, carreraId.toString(), "Carrera");
        accesoService.exigirVer(carrera);
        return repository.findByPeriodoAcademicoIdAndCarreraIdOrderByMateriaAsc(periodoId, carreraId);
    }

    public OfertaExterna crear(OfertaExternaRequest request) {
        PeriodoAcademico periodo = referenciaService.obtener(periodoAcademicoRepository,
                request.periodoAcademicoId().toString(), "PeriodoAcademico");
        Carrera carrera = referenciaService.obtener(carreraRepository, request.carreraId().toString(), "Carrera");
        accesoService.exigirEditar(carrera);
        validar(request, periodo.getId(), carrera.getId(), null);
        OfertaExterna oferta = new OfertaExterna();
        oferta.setPeriodoAcademico(periodo);
        oferta.setCarrera(carrera);
        aplicar(oferta, request);
        return repository.save(oferta);
    }

    /** El período y la carrera no cambian: se ignoran los del request. */
    public OfertaExterna actualizar(UUID id, OfertaExternaRequest request) {
        OfertaExterna oferta = obtener(id);
        accesoService.exigirEditar(oferta.getCarrera());
        validar(request, oferta.getPeriodoAcademico().getId(), oferta.getCarrera().getId(), oferta.getId());
        aplicar(oferta, request);
        return repository.save(oferta);
    }

    public void eliminar(UUID id) {
        OfertaExterna oferta = obtener(id);
        accesoService.exigirEditar(oferta.getCarrera());
        repository.delete(oferta);
    }

    private OfertaExterna obtener(UUID id) {
        return referenciaService.obtener(repository, id.toString(), "OfertaExterna");
    }

    private void aplicar(OfertaExterna oferta, OfertaExternaRequest request) {
        oferta.setMateria(request.materia().strip());
        oferta.setCodigo(vacioANulo(request.codigo()));
        oferta.setFacultad(request.facultad().strip());
        // orphanRemoval borra los grupos viejos.
        oferta.getGrupos().clear();
        for (GrupoExternoRequest datos : request.grupos()) {
            GrupoExterno grupo = new GrupoExterno();
            grupo.setOferta(oferta);
            grupo.setNumeroGrupo(datos.numeroGrupo());
            grupo.setDocente(vacioANulo(datos.docente()));
            for (SesionClaseRequest sesion : datos.sesiones()) {
                grupo.getSesiones().add(new SesionExterna(sesion.diaSemana(), sesion.horaInicio(), sesion.horaFin()));
            }
            oferta.getGrupos().add(grupo);
        }
    }

    /** Lanza la primera regla que falle. */
    private void validar(OfertaExternaRequest request, UUID periodoId, UUID carreraId, UUID ofertaId) {
        if (request.grupos().isEmpty()) {
            throw new IllegalArgumentException("Agrega al menos un grupo.");
        }
        Set<Integer> numeros = new HashSet<>();
        for (GrupoExternoRequest grupo : request.grupos()) {
            int n = grupo.numeroGrupo();
            if (!numeros.add(n)) {
                throw new IllegalArgumentException("El grupo " + n + " está repetido.");
            }
            List<SesionClaseRequest> sesiones = grupo.sesiones();
            if (sesiones.isEmpty()) {
                throw new IllegalArgumentException("El grupo " + n + " no tiene horario.");
            }
            for (SesionClaseRequest sesion : sesiones) {
                if (!sesion.horaInicio().isBefore(sesion.horaFin())) {
                    throw new IllegalArgumentException(
                            "En el grupo " + n + ", la hora de inicio debe ser anterior a la de fin.");
                }
            }
            for (int i = 0; i < sesiones.size(); i++) {
                for (int j = i + 1; j < sesiones.size(); j++) {
                    SesionClaseRequest a = sesiones.get(i);
                    SesionClaseRequest b = sesiones.get(j);
                    if (a.diaSemana() == b.diaSemana() && a.horaInicio().isBefore(b.horaFin())
                            && b.horaInicio().isBefore(a.horaFin())) {
                        throw new IllegalArgumentException("En el grupo " + n + ", dos sesiones se cruzan el "
                                + a.diaSemana().getEtiqueta().toLowerCase() + ".");
                    }
                }
            }
        }
        String materia = request.materia().strip();
        boolean repetida = repository.findByPeriodoAcademicoIdAndCarreraIdOrderByMateriaAsc(periodoId, carreraId).stream()
                .filter(otra -> !otra.getId().equals(ofertaId))
                .anyMatch(otra -> otra.getMateria().strip().equalsIgnoreCase(materia));
        if (repetida) {
            throw new IllegalArgumentException("Ya registraste " + materia + " en este semestre.");
        }
    }

    private static String vacioANulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.strip();
    }
}
