package cl.duoc.talleres360.admin.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Nombre válido para una cola o un exchange: no vacío, máximo 255 caracteres,
 * solo letras, números y . _ - : (sin espacios) y sin el prefijo "amq.",
 * que RabbitMQ reserva para sus objetos internos.
 */
@NotBlank
@Size(max = 255)
@Pattern(regexp = "^(?!amq\\.)[A-Za-z0-9._:-]+$")
@ReportAsSingleViolation
@Constraint(validatedBy = {})
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NombreRecurso {

    String message() default "debe tener 1-255 caracteres [A-Za-z0-9._:-], sin espacios ni el prefijo reservado 'amq.'";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
