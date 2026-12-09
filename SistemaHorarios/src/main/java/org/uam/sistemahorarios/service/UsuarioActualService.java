package org.uam.sistemahorarios.service;

import java.util.Optional;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.entity.Usuario;

/**
 * Usuario que hizo la petición. Está vacío si no hay sesión, por ejemplo cuando la
 * seguridad está apagada (SECURITY_ENABLED=false).
 */
@Service
public class UsuarioActualService {

    public Optional<Usuario> obtener() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        if (authentication.getPrincipal() instanceof Usuario usuario) {
            return Optional.of(usuario);
        }
        return Optional.empty();
    }
}
