package org.uam.sistemahorarios.exception;

import jakarta.validation.ConstraintViolationException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.uam.sistemahorarios.dto.ErrorResponse;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException exception) {
        return crearRespuesta(HttpStatus.NOT_FOUND, "Recurso no encontrado", List.of(exception.getMessage()));
    }

    @ExceptionHandler(ReglaHorarioException.class)
    public ResponseEntity<Object> reglaHorario(ReglaHorarioException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(exception.getMensajes());
    }

    @ExceptionHandler(DocenteExistenteException.class)
    public ResponseEntity<Object> docenteExistente(DocenteExistenteException exception) {
        Map<String, Object> mensaje = new LinkedHashMap<>();
        mensaje.put("codigo", "DOCENTE_EXISTENTE");
        mensaje.put("severidad", "ERROR");
        mensaje.put("mensaje", exception.getMessage());
        mensaje.put("docenteId", exception.getDocenteId());
        mensaje.put("disponible", exception.isDisponible());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(List.of(mensaje));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validacion(MethodArgumentNotValidException exception) {
        List<String> detalles = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList();
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Validacion invalida", detalles);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> constraint(ConstraintViolationException exception) {
        List<String> detalles = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .toList();
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Validacion invalida", detalles);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> argumento(IllegalArgumentException exception) {
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Solicitud invalida", List.of(exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> integridad(DataIntegrityViolationException exception) {
        return crearRespuesta(HttpStatus.CONFLICT, "Conflicto de integridad", List.of("Revise campos unicos o referencias existentes."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException exception) {
        return crearRespuesta(HttpStatus.FORBIDDEN, "Acceso denegado", List.of(exception.getMessage()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> autenticacion(AuthenticationException exception) {
        return crearRespuesta(HttpStatus.UNAUTHORIZED, "No autorizado", List.of(exception.getMessage()));
    }

    private ResponseEntity<ErrorResponse> crearRespuesta(HttpStatus status, String error, List<String> detalles) {
        return ResponseEntity.status(status).body(new ErrorResponse(LocalDateTime.now(), status.value(), error, detalles));
    }
}
