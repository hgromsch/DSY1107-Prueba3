package cl.duoc.talleres360.kafkaadmin.exception;

import jakarta.validation.ConstraintViolationException;
import org.apache.kafka.common.errors.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Traduce los errores de validación y del AdminClient de Kafka a un ApiError con el código HTTP que corresponde. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> cuerpoInvalido(MethodArgumentNotValidException ex) {
        List<String> detalles = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> detalles.add(e.getField() + ": " + e.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors().forEach(e -> detalles.add(e.getDefaultMessage()));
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
        return construir(HttpStatus.BAD_REQUEST, "Parámetros inválidos", ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage()).toList());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> jsonIlegible(HttpMessageNotReadableException ex) {
        return construir(HttpStatus.BAD_REQUEST,
                "El cuerpo no es JSON válido o trae un valor no permitido (estrategia: EARLIEST|LATEST|TIMESTAMP)", List.of());
    }

    @ExceptionHandler({IllegalArgumentException.class, InvalidPartitionsException.class,
            InvalidReplicationFactorException.class, InvalidConfigurationException.class,
            InvalidTopicException.class, PolicyViolationException.class, InvalidRequestException.class})
    public ResponseEntity<ApiError> invalido(RuntimeException ex) {
        return construir(HttpStatus.BAD_REQUEST, ex.getMessage(), List.of());
    }

    @ExceptionHandler({RecursoNoEncontradoException.class, UnknownTopicOrPartitionException.class,
            GroupIdNotFoundException.class})
    public ResponseEntity<ApiError> noEncontrado(RuntimeException ex) {
        return construir(HttpStatus.NOT_FOUND, ex.getMessage(), List.of());
    }

    @ExceptionHandler({RecursoProtegidoException.class, RecursoDuplicadoException.class, TopicExistsException.class,
            OperacionNoPermitidaException.class, GroupNotEmptyException.class, UnknownMemberIdException.class})
    public ResponseEntity<ApiError> conflicto(RuntimeException ex) {
        return construir(HttpStatus.CONFLICT, ex.getMessage(), List.of());
    }

    @ExceptionHandler({KafkaNoDisponibleException.class, org.apache.kafka.common.errors.TimeoutException.class})
    public ResponseEntity<ApiError> sinKafka(RuntimeException ex) {
        log.warn("Kafka no disponible: {}", ex.getMessage());
        return construir(HttpStatus.BAD_GATEWAY, "El clúster Kafka no respondió", List.of(ex.getMessage()));
    }

    @ExceptionHandler(org.apache.kafka.common.KafkaException.class)
    public ResponseEntity<ApiError> errorKafka(org.apache.kafka.common.KafkaException ex) {
        log.warn("Kafka rechazó la operación: {}", ex.toString());
        return construir(HttpStatus.BAD_GATEWAY, "Kafka rechazó la operación", List.of(ex.toString()));
    }

    private ResponseEntity<ApiError> construir(HttpStatus status, String mensaje, List<String> detalles) {
        return ResponseEntity.status(status).body(new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), mensaje, detalles));
    }
}
