package org.uam.sistemahorarios.config;

import jakarta.servlet.DispatcherType;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.uam.sistemahorarios.enums.Rol;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private static final String ADMINISTRADOR = Rol.ADMINISTRADOR.name();
    private static final String COORDINADOR = Rol.COORDINADOR.name();

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Value("${app.security.enabled:true}")
    private boolean securityEnabled;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> auth
                // Al reenviar un error a /error ya no corre el filtro JWT: si se exigiera sesión,
                // cualquier 403 o 500 llegaría al cliente como 401 y el frontend cerraría la sesión.
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(
                        "/api/auth/**",
                        "/actuator/health",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html"
                ).permitAll()
                // Cuentas, facultades y períodos: solo el administrador.
                .requestMatchers("/api/usuarios/**").hasRole(ADMINISTRADOR)
                .requestMatchers(HttpMethod.GET, "/api/facultades/**").authenticated()
                .requestMatchers("/api/facultades/**").hasRole(ADMINISTRADOR)
                .requestMatchers(HttpMethod.GET, "/api/periodos-academicos/**").authenticated()
                .requestMatchers("/api/periodos-academicos/**").hasRole(ADMINISTRADOR)
                .requestMatchers(HttpMethod.PUT, "/api/configuracion/periodo-activo").hasRole(ADMINISTRADOR)
                // Los salones los administra solo el administrador; cualquiera con sesión los lista.
                .requestMatchers(HttpMethod.POST, "/api/salones/**").hasRole(ADMINISTRADOR)
                .requestMatchers(HttpMethod.PUT, "/api/salones/**").hasRole(ADMINISTRADOR)
                .requestMatchers(HttpMethod.DELETE, "/api/salones/**").hasRole(ADMINISTRADOR)
                // Descargar el Excel cambia el estado de las clases a ENVIADO: cuenta como edición.
                .requestMatchers(HttpMethod.GET, "/api/exportaciones/*/archivo").hasRole(COORDINADOR)
                // Cualquiera con sesión puede marcar sus notificaciones como leídas.
                .requestMatchers(HttpMethod.PUT, "/api/notificaciones/*/leer").authenticated()
                // Qué se borraría con una materia o una carrera: lo consulta quien puede borrarla.
                .requestMatchers(HttpMethod.GET, "/api/materias/*/borrado", "/api/carreras/*/borrado")
                        .hasAnyRole(ADMINISTRADOR, COORDINADOR)
                // Leer: cualquiera con sesión. Lo que ve cada uno se filtra en los servicios.
                .requestMatchers(HttpMethod.GET, "/**").authenticated()
                // El horario lo arma solo el coordinador.
                .requestMatchers(
                        "/api/clases-programadas/**",
                        "/api/horario-versiones/**",
                        "/api/exportaciones/**",
                        "/api/ofertas-externas/**"
                ).hasRole(COORDINADOR)
                // El resto (catálogos y configuración): administrador o coordinador. El decano solo lee.
                .anyRequest().hasAnyRole(ADMINISTRADOR, COORDINADOR)
        );
        http.exceptionHandling(errores -> errores
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarioRepository) {
        return correo -> usuarioRepository.findByCorreoIgnoreCase(correo)
                .map(usuario -> User.withUsername(usuario.getCorreo())
                        .password(usuario.getPasswordHash())
                        .roles(usuario.getRol().name())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + correo));
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
