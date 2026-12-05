package cl.duoc.talleres360.dto;

import cl.duoc.talleres360.model.Taller;

import java.time.LocalDate;

public record TallerResponse(
        Long id,
        String nombre,
        String descripcion,
        String categoria,
        Integer cupos,
        Integer cuposDisponibles,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        String lugar,
        boolean activo,
        String nivelDemanda,
        Integer ocupacionPct
) {
    public static TallerResponse desde(Taller taller) {
        return new TallerResponse(
                taller.getId(),
                taller.getNombre(),
                taller.getDescripcion(),
                taller.getCategoria(),
                taller.getCupos(),
                taller.getCuposDisponibles(),
                taller.getFechaInicio(),
                taller.getFechaFin(),
                taller.getLugar(),
                taller.isActivo(),
                taller.getNivelDemanda(),
                taller.getOcupacionPct()
        );
    }
}
