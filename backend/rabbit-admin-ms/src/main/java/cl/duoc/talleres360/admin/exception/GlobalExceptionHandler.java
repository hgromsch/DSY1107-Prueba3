package cl.duoc.talleres360.admin.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Traduce cada error a un JSON ApiError con un mensaje claro y el código HTTP que corresponde. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> cuerpoInvalido(MethodArgumentNotValidException ex) {
        List<String> detalles = new ArrayList<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> detalles.add(e.getField() + ": " + e.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors()
                .forEach(e -> detalles.add(e.getDefaultMessage()));
        return construir(HttpStatus.BAD_REQUEST, "Parámetros inválidos", detalles);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> parametroInvalido(HandlerMethodValidationException ex) {
        List<String> detalles = ex.getAllValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(e -> r.getMethodParameter().getParameterName() + ": " + e.getDefaultMessage()))
                .toList();
        return construir(HttpStatus.BAD_REQUEST, "Parámetros inválidos", detalles);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> restriccion(ConstraintViolationException ex) {
        List<String> detalles = ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage()).toList();
        return construir(HttpStatus.BAD_REQUEST, "Parámetros inválidos", detalles);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> jsonIlegible(HttpMessageNotReadableException ex) {
        return construir(HttpStatus.BAD_REQUEST,
                "El cuerpo no es JSON válido o trae un valor no permitido "
                        + "(tipo de cola: CLASSIC|QUORUM; tipo de exchange: DIRECT|TOPIC|FANOUT|HEADERS)", List.of());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> faltaParametro(MissingServletRequestParameterException ex) {
        return construir(HttpStatus.BAD_REQUEST, "Falta el parámetro '" + ex.getParameterName() + "'", List.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> argumentoInvalido(IllegalArgumentException ex) {
        return construir(HttpStatus.BAD_REQUEST, ex.getMessage(), List.of());
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ApiError> noEncontrado(RecursoNoEncontradoException ex) {
        return construir(HttpStatus.NOT_FOUND, ex.getMessage(), List.of());
    }

    @ExceptionHandler({RecursoProtegidoException.class, RecursoDuplicadoException.class})
    public ResponseEntity<ApiError> conflicto(RuntimeException ex) {
        return construir(HttpStatus.CONFLICT, ex.getMessage(), List.of());
    }

    /**
     * RabbitMQ cierra el canal con un reply-code AMQP: 406 PRECONDITION_FAILED
     * (argumentos distintos, cola no vacía...) es un conflicto; 404 NOT_FOUND
     * es un recurso inexistente; cualquier otra cosa es un fallo del broker.
     */
    @ExceptionHandler(AmqpException.class)
    public ResponseEntity<ApiError> errorAmqp(AmqpException ex) {
        String detalle = causaRaiz(ex);
        log.warn("Operación rechazada por RabbitMQ: {}", detalle);
        if (detalle.contains("reply-code=406")) {
            return construir(HttpStatus.CONFLICT, "RabbitMQ rechazó la operación (PRECONDITION_FAILED)", List.of(detalle));
        }
        if (detalle.contains("reply-code=404")) {
            return construir(HttpStatus.NOT_FOUND, "RabbitMQ no encontró el recurso", List.of(detalle));
        }
        return construir(HttpStatus.BAD_GATEWAY, "No se pudo completar la operación en RabbitMQ", List.of(detalle));
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<ApiError> errorManagement(RestClientException ex) {
        log.warn("La API de management no respondió: {}", ex.getMessage());
        return construir(HttpStatus.BAD_GATEWAY, "La API de management de RabbitMQ no respondió", List.of(ex.getMessage()));
    }

    private static String causaRaiz(Throwable ex) {
        Throwable t = ex;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getMessage() != null ? t.getMessage() : ex.getMessage();
    }

    private ResponseEntity<ApiError> construir(HttpStatus status, String mensaje, List<String> detalles) {
        return ResponseEntity.status(status).body(new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), mensaje, detalles));
    }
}
