package cl.duoc.talleres360.admin.dto;

import java.util.List;

/** Respuesta de las operaciones de escritura: qué se hizo, sobre qué recursos. */
public record ResultadoOperacion(String operacion, List<String> recursos, String detalle) {

    public static ResultadoOperacion de(String operacion, String detalle, String... recursos) {
        return new ResultadoOperacion(operacion, List.of(recursos), detalle);
    }
}
