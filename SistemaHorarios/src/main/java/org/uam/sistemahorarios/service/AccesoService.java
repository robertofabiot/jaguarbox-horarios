package org.uam.sistemahorarios.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Usuario;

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
