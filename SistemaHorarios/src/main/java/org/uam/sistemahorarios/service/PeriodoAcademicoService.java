package org.uam.sistemahorarios.service;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.PeriodoAcademicoRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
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

    /** Al crear un período nace su versión 1 en borrador: sin ella, nadie tendría dónde armar el horario. */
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
        HorarioVersion version = new HorarioVersion();
        version.setUsuario(creador);
        version.setModificadoPor(creador);
        version.setPeriodoAcademico(periodo);
        version.setNumeroVersion(1);
        version.setEstado(EstadoVersion.BORRADOR);
        version.setObservaciones("Versión inicial del período");
        horarioVersionRepository.save(version);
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

    @Transactional
    public void eliminar(UUID id) {
        PeriodoAcademico periodo = obtener(id);
        PeriodoAcademico activo = configuracionService.obtenerConfiguracion().getPeriodoActivo();
        if (activo != null && activo.getId().equals(id)) {
            throw regla("PERIODO_ACTIVO", "No se puede borrar el período activo.");
        }
        if (horarioVersionRepository.countByPeriodoAcademicoId(id) > 0) {
            throw regla("PERIODO_CON_VERSIONES",
                    periodo.getNombre() + " tiene versiones del horario y no se puede borrar.");
        }
        periodoAcademicoRepository.delete(periodo);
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
