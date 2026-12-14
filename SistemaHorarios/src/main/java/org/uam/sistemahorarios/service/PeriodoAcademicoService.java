package org.uam.sistemahorarios.service;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.PeriodoAcademicoRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.DocentePeriodoRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.OfertaExternaRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class PeriodoAcademicoService {
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final ConfiguracionService configuracionService;
    private final UsuarioActualService usuarioActualService;
    private final UsuarioRepository usuarioRepository;
    private final CarreraRepository carreraRepository;
    private final HorarioVersionService horarioVersionService;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final ExportacionRepository exportacionRepository;
    private final DocentePeriodoRepository docentePeriodoRepository;
    private final OfertaExternaRepository ofertaExternaRepository;

    public List<PeriodoAcademico> listar() {
        return periodoAcademicoRepository.findAll().stream()
                .sorted(Comparator.comparing(PeriodoAcademico::getAnio).reversed()
                        .thenComparing(Comparator.comparing(PeriodoAcademico::getSemestre).reversed()))
                .toList();
    }

    public PeriodoAcademico obtener(UUID id) {
        return periodoAcademicoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("PeriodoAcademico no encontrado: " + id));
    }

    public PeriodoAcademico activo() {
        PeriodoAcademico activo = configuracionService.obtenerConfiguracion().getPeriodoActivo();
        if (activo == null) {
            throw new RecursoNoEncontradoException("No hay período académico activo.");
        }
        return activo;
    }

    /** Al crear un período nace la versión 1 de cada carrera-semestre */
    @Transactional
    public PeriodoAcademico crear(PeriodoAcademicoRequest request) {
        validarFechas(request);
        String nombre = PeriodoAcademico.nombrePara(request.anio(), request.semestre());
        if (periodoAcademicoRepository.existsByAnioAndSemestre(request.anio(), request.semestre())) {
            throw regla("PERIODO_DUPLICADO", "Ya existe el período " + nombre + ".");
        }
        PeriodoAcademico periodo = new PeriodoAcademico();
        periodo.setAnio(request.anio());
        periodo.setSemestre(request.semestre());
        periodo.setNombre(nombre);
        periodo.setFechaInicio(request.fechaInicio());
        periodo.setFechaFin(request.fechaFin());
        periodo = periodoAcademicoRepository.save(periodo);

        Usuario creador = usuarioActualService.obtener()
                .flatMap(usuario -> usuarioRepository.findById(usuario.getId()))
                .or(() -> usuarioRepository.findFirstByRolOrderByFechaCreacionAsc(Rol.ADMINISTRADOR))
                .orElseThrow(() -> new IllegalArgumentException(
                        "No hay un administrador para registrar la versión inicial."));
        for (Carrera carrera : carreraRepository.findAll()) {
            horarioVersionService.crearVersionInicial(periodo, carrera, creador);
        }
        return periodo;
    }

    /** Un período solo cambia de fechas: su año y semestre no cambian. */
    @Transactional
    public PeriodoAcademico actualizar(UUID id, PeriodoAcademicoRequest request) {
        PeriodoAcademico periodo = obtener(id);
        if (!request.anio().equals(periodo.getAnio()) || !request.semestre().equals(periodo.getSemestre())) {
            throw new IllegalArgumentException("El año y el semestre de un período no cambian.");
        }
        validarFechas(request);
        periodo.setFechaInicio(request.fechaInicio());
        periodo.setFechaFin(request.fechaFin());
        return periodoAcademicoRepository.save(periodo);
    }

    /**
     * Borra un período creado por error, junto con las versiones 1 que nacieron con él. El activo no se
     * borra, ni uno que ya tenga trabajo: una versión 2 o posterior, clases o exportaciones.
     */
    @Transactional
    public void eliminar(UUID id) {
        PeriodoAcademico periodo = obtener(id);
        PeriodoAcademico activo = configuracionService.obtenerConfiguracion().getPeriodoActivo();
        if (activo != null && activo.getId().equals(id)) {
            throw regla("PERIODO_ACTIVO", "No se puede borrar el período activo.");
        }
        List<HorarioVersion> versiones = horarioVersionRepository.findByPeriodoAcademicoIdOrderByNumeroVersionDesc(id);
        List<String> conTrabajo = versiones.stream()
                .filter(this::tieneTrabajo)
                .map(version -> version.getCarrera().descripcionCorta())
                .distinct()
                .sorted()
                .toList();
        if (!conTrabajo.isEmpty()) {
            throw regla("PERIODO_CON_VERSIONES", periodo.getNombre() + " ya tiene trabajo en los horarios de "
                    + enumerar(conTrabajo) + ". Solo se borra un período cuyas versiones 1 están vacías.");
        }
        if (ofertaExternaRepository.existsByPeriodoAcademicoId(id)) {
            throw regla("PERIODO_CON_MATERIAS_EXTERNAS", periodo.getNombre()
                    + " tiene materias externas registradas. Bórralas antes de borrar el período.");
        }
        horarioVersionRepository.deleteAll(versiones);
        docentePeriodoRepository.borrarDelPeriodo(id);
        periodoAcademicoRepository.delete(periodo);
    }

    private boolean tieneTrabajo(HorarioVersion version) {
        return version.getNumeroVersion() != 1
                || claseProgramadaRepository.countByHorarioVersionId(version.getId()) > 0
                || exportacionRepository.existsByHorarioVersionId(version.getId());
    }

    /** "A", "A y B", "A, B y C". */
    private static String enumerar(List<String> nombres) {
        int ultimo = nombres.size() - 1;
        return ultimo == 0
                ? nombres.get(0)
                : String.join(", ", nombres.subList(0, ultimo)) + " y " + nombres.get(ultimo);
    }

    private static void validarFechas(PeriodoAcademicoRequest request) {
        if (request.fechaInicio().isAfter(request.fechaFin())) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la de fin.");
        }
    }

    private static ReglaHorarioException regla(String codigo, String mensaje) {
        return new ReglaHorarioException(List.of(ValidacionMensaje.error(codigo, mensaje)));
    }
}
