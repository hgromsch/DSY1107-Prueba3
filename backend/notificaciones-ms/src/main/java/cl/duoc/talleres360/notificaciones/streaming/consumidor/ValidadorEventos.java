package cl.duoc.talleres360.notificaciones.streaming.consumidor;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/** Valida el DTO recibido con sus anotaciones (Bean Validation) antes de tocar el dominio. */
@Component
public class ValidadorEventos {

    private final Validator validator;

    public ValidadorEventos(Validator validator) {
        this.validator = validator;
    }

    public <T> T validar(T evento) {
        if (evento == null) {
            throw new EventoInvalidoException("Payload vacío (null)");
        }
        Set<ConstraintViolation<T>> violaciones = validator.validate(evento);
        if (!violaciones.isEmpty()) {
            String detalle = violaciones.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw new EventoInvalidoException("Evento inválido: " + detalle);
        }
        return evento;
    }
}
