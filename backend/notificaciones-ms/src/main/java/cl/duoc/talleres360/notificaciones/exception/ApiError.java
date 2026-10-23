package cl.duoc.talleres360.notificaciones.exception;

import java.time.Instant;
import java.util.List;

public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        List<String> detalles
) {
}
