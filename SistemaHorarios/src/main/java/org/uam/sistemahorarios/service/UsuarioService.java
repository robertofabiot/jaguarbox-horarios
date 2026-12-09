package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.UsuarioRequest;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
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
        Usuario usuario = new Usuario();
        aplicar(usuario, request, true);
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Usuario actualizar(UUID id, UsuarioRequest request) {
        Usuario usuario = obtener(id);
        aplicar(usuario, request, request.password() != null && !request.password().isBlank());
        return usuarioRepository.save(usuario);
    }

    public void eliminar(UUID id) {
        usuarioRepository.delete(obtener(id));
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
