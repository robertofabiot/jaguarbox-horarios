package org.uam.sistemahorarios.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.Rol;

/**
 * Reglas de qué carreras puede ver o editar el usuario de la sesión.
 *
 * <ul>
 *   <li>Administrador: ve todas, no edita horarios.</li>
 *   <li>Decano: ve las carreras de su facultad, no edita.</li>
 *   <li>Coordinador: ve y edita los semestres de su carrera.</li>
 * </ul>
 *
 * Sin sesión (seguridad apagada) no hay restricciones.
 */
@Service
@RequiredArgsConstructor
public class AccesoService {
    private final UsuarioActualService usuarioActualService;

    public Optional<Usuario> usuario() {
        return usuarioActualService.obtener();
    }

    public boolean puedeVer(Carrera carrera) {
        return usuario().map(usuario -> switch (usuario.getRol()) {
            case ADMINISTRADOR -> true;
            case DECANO -> esDeSuFacultad(usuario, carrera);
            case COORDINADOR -> esDeSuCarrera(usuario, carrera);
        }).orElse(true);
    }

    public boolean puedeVer(ClaseProgramada clase) {
        return clase.getCarreras().stream().anyMatch(this::puedeVer);
    }

    public void exigirVer(Carrera carrera) {
        if (!puedeVer(carrera)) {
            throw new AccessDeniedException("No tienes acceso a la carrera " + carrera.getNombre() + ".");
        }
    }

    public void exigirVer(ClaseProgramada clase) {
        if (!puedeVer(clase)) {
            throw new AccessDeniedException("No tienes acceso a esta clase.");
        }
    }

    public boolean puedeEditar(Carrera carrera) {
        return usuario().map(usuario -> esDeSuCarrera(usuario, carrera)).orElse(true);
    }

    public void exigirEditar(Carrera carrera) {
        if (!puedeEditar(carrera)) {
            throw new AccessDeniedException("Solo el coordinador de " + carrera.getNombre() + " puede modificar su horario.");
        }
    }

    /**
     * La clase debe incluir al menos un semestre de la carrera del coordinador.
     */
    public void exigirIncluirSuCarrera(ClaseProgramada clase) {
        usuario().ifPresent(usuario -> {
            if (clase.getCarreras().stream().noneMatch(carrera -> esDeSuCarrera(usuario, carrera))) {
                throw new AccessDeniedException("La clase debe incluir al menos un semestre de tu carrera.");
            }
        });
    }

    /**
     * Una clase solo de la carrera del coordinador la edita él. Una clase compartida con otras
     * carreras la edita solo quien la creó; si no se sabe quién (clases anteriores), cualquier
     * coordinador de una de sus carreras.
     */
    public void exigirEditar(ClaseProgramada clase) {
        if (!puedeEditar(clase)) {
            throw new AccessDeniedException(clase.getCreadoPor() != null
                    ? "Solo " + clase.getCreadoPor().getNombreCompleto() + ", que creó esta clase compartida, puede modificarla."
                    : "Esta clase no es de tu carrera.");
        }
    }

    public boolean puedeEditar(ClaseProgramada clase) {
        return usuario().map(usuario -> {
            boolean soloDeSuCarrera = clase.getCarreras().stream().allMatch(carrera -> esDeSuCarrera(usuario, carrera));
            if (soloDeSuCarrera) {
                return true;
            }
            if (clase.getCreadoPor() != null) {
                return clase.getCreadoPor().getId().equals(usuario.getId());
            }
            return clase.getCarreras().stream().anyMatch(carrera -> esDeSuCarrera(usuario, carrera));
        }).orElse(true);
    }

    /**
     * Un coordinador edita una materia que no está en el plan de ninguna carrera o que está en
     * el plan de la suya. Requiere que las carreras de la materia estén cargadas.
     */
    public void exigirEditar(Materia materia) {
        usuario().ifPresent(usuario -> {
            if (usuario.getRol() == Rol.COORDINADOR
                    && !materia.getCarreras().isEmpty()
                    && materia.getCarreras().stream().noneMatch(carrera -> esDeSuCarrera(usuario, carrera))) {
                throw new AccessDeniedException("La materia " + materia.getNombre()
                        + " no está en el plan de tu carrera.");
            }
        });
    }

    /**
     * Un coordinador solo crea, edita o borra los semestres de su carrera. El administrador, todos.
     */
    public void exigirEditarSemestresDe(String codigoCarrera) {
        usuario().ifPresent(usuario -> {
            if (usuario.getRol() == Rol.COORDINADOR
                    && (codigoCarrera == null || !codigoCarrera.equalsIgnoreCase(usuario.getCodigoCarrera()))) {
                throw new AccessDeniedException("Solo puedes modificar los semestres de tu carrera ("
                        + usuario.getCodigoCarrera() + ").");
            }
        });
    }

    public static boolean esDeSuCarrera(Usuario usuario, Carrera carrera) {
        return usuario.getCodigoCarrera() != null
                && carrera.getCodigo() != null
                && usuario.getCodigoCarrera().equalsIgnoreCase(carrera.getCodigo());
    }

    private static boolean esDeSuFacultad(Usuario usuario, Carrera carrera) {
        return usuario.getFacultad() != null
                && carrera.getFacultad() != null
                && usuario.getFacultad().getId().equals(carrera.getFacultad().getId());
    }
}
