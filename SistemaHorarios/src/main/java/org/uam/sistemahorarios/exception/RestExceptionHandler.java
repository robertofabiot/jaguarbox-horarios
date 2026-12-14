package org.uam.sistemahorarios.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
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
        List<String> detalles = exception.getBindingResult().getAllErrors().stream()
                .map(error -> MensajesDeValidacion.de(
                        error instanceof FieldError campo ? campo.getField() : error.getObjectName(),
                        error.contains(ConstraintViolation.class) ? error.unwrap(ConstraintViolation.class) : null))
                .distinct()
                .toList();
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Datos inválidos", detalles);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> constraint(ConstraintViolationException exception) {
        List<String> detalles = exception.getConstraintViolations().stream()
                .map(violacion -> MensajesDeValidacion.de(violacion.getPropertyPath().toString(), violacion))
                .distinct()
                .toList();
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Datos inválidos", detalles);
    }

    /** El cuerpo no se pudo leer: JSON mal formado, o un valor que no es del tipo del campo (un día o una modalidad que no existe). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> ilegible(HttpMessageNotReadableException exception) {
        String detalle = "Algún dato no tiene el formato esperado. Revisa los campos e intenta de nuevo.";
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Datos inválidos", List.of(detalle));
    }

    /** Un parámetro de la URL (un id, una fecha, un día) no tiene el formato esperado. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> parametro(MethodArgumentTypeMismatchException exception) {
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                List.of("El valor " + MensajesDeValidacion.conDe(MensajesDeValidacion.nombreDe(exception.getName()))
                        + " no es válido."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> argumento(IllegalArgumentException exception) {
        return crearRespuesta(HttpStatus.BAD_REQUEST, "Solicitud inválida", List.of(exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> integridad(DataIntegrityViolationException exception) {
        return crearRespuesta(HttpStatus.CONFLICT, "Conflicto de integridad", List.of("Ya existe un registro con esos datos, o los datos apuntan a algo que no existe."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException exception) {
        // Los mensajes propios ya están en español; el de Spring Security ("Access Denied") no.
        String detalle = "Access Denied".equals(exception.getMessage())
                ? "No tienes permiso para hacer esto."
                : exception.getMessage();
        return crearRespuesta(HttpStatus.FORBIDDEN, "Acceso denegado", List.of(detalle));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> autenticacion(AuthenticationException exception) {
        return crearRespuesta(HttpStatus.UNAUTHORIZED, "No autorizado", List.of(exception.getMessage()));
    }

    private ResponseEntity<ErrorResponse> crearRespuesta(HttpStatus status, String error, List<String> detalles) {
        return ResponseEntity.status(status).body(new ErrorResponse(LocalDateTime.now(), status.value(), error, detalles));
    }
}
