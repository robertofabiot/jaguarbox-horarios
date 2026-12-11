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
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;

/**
 * Catálogo único de docentes. Un docente que da clases en varias carreras es un solo registro.
 *
 * <p>Un docente está vinculado a una carrera si tiene clases en ella. Sus datos personales solo
 * los ve quien puede ver alguna de esas carreras; los demás ven nombre y grado. Un docente sin
 * clases todavía no es de nadie: cualquier coordinador lo ve completo y lo edita.
 */
@Service
@RequiredArgsConstructor
public class DocenteService {
    private final DocenteRepository docenteRepository;
    private final CarreraRepository carreraRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final AccesoService accesoService;

    /**
     * Con una carrera (o, si no se indica, la del coordinador de la sesión) primero van los
     * docentes que ya dieron clase en ella y luego el resto, cada grupo por apellido.
     */
    @Transactional(readOnly = true)
    public List<Docente> listar(UUID carreraId) {
        String codigoCarrera = carreraId != null
                ? carreraRepository.findById(carreraId).map(Carrera::getCodigo).orElse(null)
                : accesoService.usuario().map(Usuario::getCodigoCarrera).orElse(null);
        List<Docente> docentes;
        if (codigoCarrera == null) {
            docentes = docenteRepository.findAll();
        } else {
            Set<UUID> deLaCarrera = new HashSet<>(claseProgramadaRepository.idsDeDocentesDeCarrera(codigoCarrera));
            docentes = docenteRepository.findAllByOrderByApellidosAscNombresAsc().stream()
                    .sorted(Comparator.comparing((Docente docente) -> !deLaCarrera.contains(docente.getId())))
                    .toList();
        }
        return conDatosVisibles(docentes);
    }

    @Transactional(readOnly = true)
    public List<Docente> ordenados() {
        return conDatosVisibles(docenteRepository.findAllByOrderByApellidosAscNombresAsc());
    }

    @Transactional(readOnly = true)
    public Docente consultar(UUID id) {
        return conDatosVisibles(List.of(obtener(id))).get(0);
    }

    @Transactional
    public Docente crear(Docente request) {
        return docenteRepository.save(request);
    }

    @Transactional
    public Docente actualizar(UUID id, Docente request) {
        Docente entity = obtener(id);
        exigirEditar(entity);
        entity.setNombres(request.getNombres());
        entity.setApellidos(request.getApellidos());
        entity.setCorreoInstitucional(request.getCorreoInstitucional());
        entity.setTelefono(request.getTelefono());
        entity.setExpDocente(request.getExpDocente());
        entity.setExpLaboral(request.getExpLaboral());
        entity.setUltimoGradoAcad(request.getUltimoGradoAcad());
        entity.setEstadoCivil(request.getEstadoCivil());
        entity.setDomicilio(request.getDomicilio());
        entity.setSexo(request.getSexo());
        return docenteRepository.save(entity);
    }

    /**
     * Cambia solo el color. Va aparte del PUT completo porque un coordinador no siempre recibe todos
     * los datos de un docente: el PUT completo no cambia el color y esta ruta no toca nada más.
     */
    @Transactional
    public Docente cambiarColor(UUID id, String color) {
        Docente entity = obtener(id);
        entity.setColor(color == null ? null : color.toUpperCase());
        return conDatosVisibles(List.of(docenteRepository.save(entity))).get(0);
    }

    @Transactional
    public void eliminar(UUID id) {
        Docente entity = obtener(id);
        exigirEditar(entity);
        long clases = claseProgramadaRepository.countByDocenteId(id);
        if (clases > 0) {
            throw ReglaHorarioException.enUso("DOCENTE_CON_CLASES",
                    "El docente " + entity.getNombres() + " " + entity.getApellidos(), clases);
        }
        docenteRepository.delete(entity);
    }

    private Docente obtener(UUID id) {
        return docenteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Docente no encontrado: " + id));
    }

    /**
     * El coordinador edita a los docentes vinculados a su carrera y a los que no tienen clases.
     */
    private void exigirEditar(Docente docente) {
        accesoService.usuario()
                .filter(usuario -> usuario.getRol() == Rol.COORDINADOR)
                .ifPresent(coordinador -> {
                    if (!conAccesoCompleto().contains(docente.getId())) {
                        throw new AccessDeniedException(docente.getNombres() + " " + docente.getApellidos()
                                + " da clases en otras carreras y no en la tuya.");
                    }
                });
    }

    private List<Docente> conDatosVisibles(List<Docente> docentes) {
        if (accesoService.usuario().map(usuario -> usuario.getRol() == Rol.ADMINISTRADOR).orElse(true)) {
            return docentes;
        }
        Set<UUID> conAcceso = conAccesoCompleto();
        return docentes.stream()
                .map(docente -> conAcceso.contains(docente.getId()) ? docente : soloNombreYGrado(docente))
                .toList();
    }

    /**
     * Docentes que el usuario de la sesión ve completos: los de sus carreras y los que no tienen
     * clases. Solo se llama con sesión de coordinador o decano.
     */
    private Set<UUID> conAccesoCompleto() {
        Usuario usuario = accesoService.usuario().orElseThrow();
        Set<UUID> conClases = new HashSet<>(claseProgramadaRepository.idsDeDocentesConClases());
        Set<UUID> resultado = new HashSet<>();
        docenteRepository.findAll().stream()
                .map(Docente::getId)
                .filter(id -> !conClases.contains(id))
                .forEach(resultado::add);
        if (usuario.getRol() == Rol.COORDINADOR && usuario.getCodigoCarrera() != null) {
            resultado.addAll(claseProgramadaRepository.idsDeDocentesDeCarrera(usuario.getCodigoCarrera()));
        } else if (usuario.getRol() == Rol.DECANO && usuario.getFacultad() != null) {
            resultado.addAll(claseProgramadaRepository.idsDeDocentesDeFacultad(usuario.getFacultad().getId()));
        }
        return resultado;
    }

    private static Docente soloNombreYGrado(Docente docente) {
        Docente publico = new Docente();
        publico.setId(docente.getId());
        publico.setNombres(docente.getNombres());
        publico.setApellidos(docente.getApellidos());
        publico.setUltimoGradoAcad(docente.getUltimoGradoAcad());
        publico.setColor(docente.getColor());
        publico.setExpDocente(null);
        publico.setExpLaboral(null);
        return publico;
    }
}
