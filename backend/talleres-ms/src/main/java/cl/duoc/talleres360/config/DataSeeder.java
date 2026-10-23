package cl.duoc.talleres360.config;

import cl.duoc.talleres360.model.Taller;
import cl.duoc.talleres360.repository.TallerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Carga talleres de ejemplo solo si la tabla está vacía. Útil para demostrar
 * el flujo de solicitud/aprobación sin depender de un cliente REST externo.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final TallerRepository tallerRepository;

    public DataSeeder(TallerRepository tallerRepository) {
        this.tallerRepository = tallerRepository;
    }

    @Override
    public void run(String... args) {
        if (tallerRepository.count() > 0) {
            return;
        }
        crear("Introducción a AWS", "Fundamentos de nube: cómputo, redes y almacenamiento.", "Cloud",
                20, LocalDate.now().plusDays(7), LocalDate.now().plusDays(7), "Taite 7");
        crear("Spring Boot y Seguridad con JWT", "Construcción de APIs REST protegidas con OAuth2.", "Backend",
                15, LocalDate.now().plusDays(10), LocalDate.now().plusDays(10), "Taite 7");
        crear("React desde cero", "Componentes, hooks y consumo de APIs.", "Frontend",
                18, LocalDate.now().plusDays(14), LocalDate.now().plusDays(14), "Taite 7");
    }

    private void crear(String nombre, String descripcion, String categoria, int cupos,
                        LocalDate inicio, LocalDate fin, String lugar) {
        Taller taller = new Taller();
        taller.setNombre(nombre);
        taller.setDescripcion(descripcion);
        taller.setCategoria(categoria);
        taller.setCupos(cupos);
        taller.setCuposDisponibles(cupos);
        taller.setFechaInicio(inicio);
        taller.setFechaFin(fin);
        taller.setLugar(lugar);
        taller.setActivo(true);
        tallerRepository.save(taller);
    }
}
