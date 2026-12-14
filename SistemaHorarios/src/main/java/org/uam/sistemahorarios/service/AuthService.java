package org.uam.sistemahorarios.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.AuthRequest;
import org.uam.sistemahorarios.dto.AuthResponse;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthResponse login(AuthRequest request) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(request.correo())
                .orElseThrow(() -> new BadCredentialsException("El correo o la contraseña no son correctos."));
        if (!passwordEncoder.matches(request.password(), usuario.getPasswordHash())) {
            throw new BadCredentialsException("El correo o la contraseña no son correctos.");
        }
        if (!usuario.isHabilitada()) {
            throw new AccessDeniedException("Tu cuenta está desactivada. Pide al administrador que la active.");
        }
        return respuesta(usuario);
    }

    private AuthResponse respuesta(Usuario usuario) {
        return new AuthResponse(
                jwtService.generarToken(usuario),
                "Bearer",
                usuario.getId().toString(),
                usuario.getNombreCompleto(),
                usuario.getCorreo(),
                usuario.getRol(),
                usuario.getFacultad() == null ? null : usuario.getFacultad().getId().toString(),
                usuario.getCodigoCarrera()
        );
    }
}
