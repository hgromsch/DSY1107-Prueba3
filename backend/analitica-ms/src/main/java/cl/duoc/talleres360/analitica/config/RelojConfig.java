package cl.duoc.talleres360.analitica.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class RelojConfig {

    /** Reloj inyectable: las pruebas pueden fijar la hora. */
    @Bean
    public Clock reloj() {
        return Clock.systemUTC();
    }
}
