package pe.edu.utp.clink.api.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@Profile("prod")
public class PlanInicialConfig {

    @Bean
    ApplicationRunner inicializarPlanGratuito(JdbcTemplate jdbcTemplate) {
        return args -> jdbcTemplate.update("""
                INSERT INTO planes (
                    nombre, limite_recursos, permite_qr_propio, permite_etiquetas,
                    permite_exportar, permite_desactivar, precio, descripcion
                )
                VALUES ('Plan Gratuito', 10, false, false, false, false, 0, 'Plan gratuito de CLINK')
                ON CONFLICT (nombre) DO NOTHING
                """);
    }
}