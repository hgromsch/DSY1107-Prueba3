package cl.duoc.talleres360.admin.dto;

import java.util.List;
import java.util.Map;

public record ColaInfo(
        String nombre,
        String tipo,
        boolean durable,
        long mensajes,
        long mensajesListos,
        long mensajesSinAck,
        int consumidores,
        String nodoLider,
        List<String> miembros,
        Map<String, Object> argumentos,
        boolean protegida
) {
}
