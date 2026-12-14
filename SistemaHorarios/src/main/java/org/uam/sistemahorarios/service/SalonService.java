package org.uam.sistemahorarios.service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Salon;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.DiaSemana;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.SalonRepository;
import org.uam.sistemahorarios.repository.SesionClaseRepository;

/**
 * Los salones y cuándo están ocupados. Un salón está ocupado por una sesión que lo usa el mismo
 * día en horas que se cruzan, en el mismo período y en la versión vigente de su carrera-semestre:
 * las versiones viejas y las clases borradas no ocupan salones.
 */
@Service
@RequiredArgsConstructor
public class SalonService {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final SalonRepository salonRepository;
    private final SesionClaseRepository sesionClaseRepository;
    private final VersionesVigentes versionesVigentes;

    @Transactional(readOnly = true)
    public List<Salon> listar() {
        return salonRepository.findAll(Sort.by("codigo"));
    }

    @Transactional(readOnly = true)
    public Salon obtener(UUID id) {
        return salonRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Salon no encontrado: " + id));
    }

    @Transactional
    public Salon crear(Salon request) {
        return salonRepository.save(request);
    }

    @Transactional
    public Salon actualizar(UUID id, Salon request) {
        Salon entity = obtener(id);
        entity.setCodigo(request.getCodigo());
        entity.setEdificio(request.getEdificio());
        entity.setCapacidad(request.getCapacidad());
        entity.setTipo(request.getTipo());
        return salonRepository.save(entity);
    }

    @Transactional
    public void eliminar(UUID id) {
        Salon salon = obtener(id);
        long sesiones = sesionClaseRepository.countBySalonId(id);
        if (sesiones > 0) {
            throw new ReglaHorarioException(List.of(ValidacionMensaje.error("SALON_EN_USO",
                    "El salón " + salon.getCodigo() + " está asignado a " + sesiones
                            + (sesiones == 1 ? " sesión" : " sesiones") + ". Quítalo de ellas primero.")));
        }
        salonRepository.delete(salon);
    }

    /** La sesión que ocupa el salón en esa franja, sin contar las de {@code claseExcluida}. */
    @Transactional(readOnly = true)
    public Optional<SesionClase> ocupante(Salon salon, UUID periodoId, DiaSemana dia, LocalTime inicio,
                                          LocalTime fin, UUID claseExcluida) {
        return sesionClaseRepository.queUsanElSalon(salon.getId(), periodoId, dia, inicio, fin).stream()
                .filter(sesion -> !sesion.getClaseProgramada().getId().equals(claseExcluida))
                .filter(sesion -> versionesVigentes.esVigente(sesion.getClaseProgramada().getHorarioVersion()))
                .findFirst();
    }

    /** Los salones sin ocupante en esa franja, por código. */
    @Transactional(readOnly = true)
    public List<Salon> libres(UUID periodoId, DiaSemana dia, LocalTime inicio, LocalTime fin) {
        if (!inicio.isBefore(fin)) {
            throw new IllegalArgumentException("La hora de inicio debe ser anterior a la de fin.");
        }
        return listar().stream()
                .filter(salon -> ocupante(salon, periodoId, dia, inicio, fin, null).isEmpty())
                .toList();
    }

    /** El error de un salón que ya usa otra sesión, con quién lo ocupa. */
    public ValidacionMensaje mensajeDeOcupado(Salon salon, SesionClase ocupante) {
        ClaseProgramada clase = ocupante.getClaseProgramada();
        return ValidacionMensaje.error("SALON_OCUPADO",
                "El salón " + salon.getCodigo() + " ya está ocupado el "
                        + ocupante.getDiaSemana().getEtiqueta().toLowerCase() + " de "
                        + ocupante.getHoraInicio().format(HORA) + " a " + ocupante.getHoraFin().format(HORA)
                        + " por " + clase.getMateria().getNombre() + ", grupo " + clase.getNumeroGrupo()
                        + " (" + clase.getHorarioVersion().getCarrera().descripcionCorta() + ").");
    }
}
