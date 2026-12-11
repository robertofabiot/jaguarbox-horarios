package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.UsuarioRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.FacultadRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final FacultadRepository facultadRepository;
    private final CarreraRepository carreraRepository;
    private final ReferenciaService referenciaService;
    private final UsuarioActualService usuarioActualService;

    public List<Usuario> listar() {
        return usuarioRepository.findAll();
    }

    public Usuario obtener(UUID id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado: " + id));
    }

    @Transactional
    public Usuario crear(UsuarioRequest request) {
        if (usuarioRepository.existsByCorreoIgnoreCase(request.correo())) {
            throw new IllegalArgumentException("Ya existe un usuario con ese correo.");
        }
        if (request.password() == null || request.password().isBlank()) {
            throw new IllegalArgumentException("La contraseña inicial es obligatoria.");
        }
        Usuario usuario = new Usuario();
        aplicar(usuario, request, true);
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Usuario actualizar(UUID id, UsuarioRequest request) {
        Usuario usuario = obtener(id);
        if (usuario.getRol() == Rol.ADMINISTRADOR && usuario.isHabilitada()
                && request.rol() != Rol.ADMINISTRADOR && esElUltimoAdministrador()) {
            throw regla("ULTIMO_ADMINISTRADOR",
                    "No puedes quitar el rol de administrador a la última cuenta de administrador habilitada.");
        }
        aplicar(usuario, request, request.password() != null && !request.password().isBlank());
        return usuarioRepository.save(usuario);
    }

    /** Una cuenta deshabilitada no inicia sesión, pero sigue en el historial de las versiones y las clases. */
    @Transactional
    public Usuario desactivar(UUID id) {
        Usuario usuario = obtener(id);
        if (usuarioActualService.obtener().map(actual -> actual.getId().equals(id)).orElse(false)) {
            throw regla("CUENTA_PROPIA", "No puedes desactivar tu propia cuenta.");
        }
        if (usuario.getRol() == Rol.ADMINISTRADOR && usuario.isHabilitada() && esElUltimoAdministrador()) {
            throw regla("ULTIMO_ADMINISTRADOR",
                    "No puedes desactivar la última cuenta de administrador habilitada.");
        }
        usuario.setHabilitada(false);
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Usuario activar(UUID id) {
        Usuario usuario = obtener(id);
        usuario.setHabilitada(true);
        return usuarioRepository.save(usuario);
    }

    /** Las cuentas no se borran: borrar un usuario dejaría sin referencia las versiones y clases que creó. */
    public void eliminar(UUID id) {
        throw regla("CUENTA_NO_BORRABLE",
                "Las cuentas no se borran porque quedan en el historial de las versiones. Desactívala.");
    }

    private boolean esElUltimoAdministrador() {
        return usuarioRepository.countByRolAndHabilitadaTrue(Rol.ADMINISTRADOR) <= 1;
    }

    private static ReglaHorarioException regla(String codigo, String mensaje) {
        return new ReglaHorarioException(List.of(ValidacionMensaje.error(codigo, mensaje)));
    }

    private void aplicar(Usuario usuario, UsuarioRequest request, boolean actualizarPassword) {
        usuario.setNombreCompleto(request.nombreCompleto());
        usuario.setCorreo(request.correo());
        usuario.setRol(request.rol());
        aplicarAmbito(usuario, request);
        if (actualizarPassword) {
            usuario.setPasswordHash(passwordEncoder.encode(request.password()));
        }
    }

    /**
     * El decano queda ligado a una facultad y el coordinador a una carrera (todos sus semestres,
     * por código). El administrador no tiene ámbito.
     */
    private void aplicarAmbito(Usuario usuario, UsuarioRequest request) {
        switch (request.rol()) {
            case DECANO -> {
                if (request.facultadId() == null || request.facultadId().isBlank()) {
                    throw new IllegalArgumentException("El decano debe tener una facultad.");
                }
                usuario.setFacultad(referenciaService.obtener(facultadRepository, request.facultadId(), "Facultad"));
                usuario.setCodigoCarrera(null);
            }
            case COORDINADOR -> {
                if (request.codigoCarrera() == null || request.codigoCarrera().isBlank()) {
                    throw new IllegalArgumentException("El coordinador debe tener una carrera.");
                }
                List<Carrera> semestres = carreraRepository.findByCodigoIgnoreCase(request.codigoCarrera().trim());
                if (semestres.isEmpty()) {
                    throw new IllegalArgumentException("No existe una carrera con el código " + request.codigoCarrera() + ".");
                }
                usuario.setCodigoCarrera(semestres.get(0).getCodigo());
                usuario.setFacultad(semestres.get(0).getFacultad());
            }
            case ADMINISTRADOR -> {
                usuario.setFacultad(null);
                usuario.setCodigoCarrera(null);
            }
        }
    }
}
