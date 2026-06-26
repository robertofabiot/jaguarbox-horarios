package org.uam.sistemahorarios.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.AuthRequest;
import org.uam.sistemahorarios.dto.AuthResponse;
import org.uam.sistemahorarios.dto.UsuarioRequest;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UsuarioRepository usuarioRepository;
    private final UsuarioService usuarioService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthResponse registrar(UsuarioRequest request) {
        Usuario usuario = usuarioService.crear(request);
        return respuesta(usuario);
    }

    public AuthResponse login(AuthRequest request) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(request.correo())
                .orElseThrow(() -> new BadCredentialsException("Credenciales invalidas"));
        if (!Boolean.TRUE.equals(usuario.getActivo()) || !passwordEncoder.matches(request.password(), usuario.getPasswordHash())) {
            throw new BadCredentialsException("Credenciales invalidas");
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
                usuario.getRol()
        );
    }
}
