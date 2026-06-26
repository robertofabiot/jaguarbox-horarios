package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.UsuarioRequest;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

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
        usuario.setActivo(request.activo() == null ? true : request.activo());
        usuario.setRol(request.rol());
        if (actualizarPassword) {
            usuario.setPasswordHash(passwordEncoder.encode(request.password()));
        }
    }
}
