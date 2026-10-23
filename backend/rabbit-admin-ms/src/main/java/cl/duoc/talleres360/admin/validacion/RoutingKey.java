package cl.duoc.talleres360.admin.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Routing / binding key: puede ser vacía (exchanges fanout), máximo 255
 * caracteres, sin espacios. Admite los comodines * y # de los exchanges topic.
 */
@NotNull
@Size(max = 255)
@Pattern(regexp = "^[A-Za-z0-9._:*#-]*$")
@ReportAsSingleViolation
@Constraint(validatedBy = {})
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface RoutingKey {

    String message() default "debe tener 0-255 caracteres [A-Za-z0-9._:*#-], sin espacios";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
