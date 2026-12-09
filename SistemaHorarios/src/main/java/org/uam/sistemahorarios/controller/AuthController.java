package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.dto.AuthRequest;
import org.uam.sistemahorarios.dto.AuthResponse;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.service.AuthService;
import org.uam.sistemahorarios.service.UsuarioActualService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final UsuarioActualService usuarioActualService;

    @GetMapping("/me")
    public Usuario me() {
        return usuarioActualService.obtener()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("No hay una sesión iniciada."));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
