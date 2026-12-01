package co.edu.uptc.salas_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/**
 * Metadatos de la documentación OpenAPI (Swagger UI en /swagger-ui.html, JSON en /v3/api-docs).
 * No se define "servers": springdoc usa la URL desde la que se abre Swagger, así que funciona igual
 * en 127.0.0.1 (local/Docker) y por Tailscale.
 */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI salasOpenAPI() {
        return new OpenAPI().info(new Info()
            .title("Lobby (salas-service) - muCARD")
            .description("Salas de juego de muCARD: crear, unirse, marcarse listo, iniciar y salir de una sala, "
                + "y estadísticas de los jugadores (partidas, victorias, rachas e historial). "
                + "Las partidas se crean en el Game Engine y su final llega por Kafka (topic mucard.game.lifecycle). "
                + "No hay autenticación: el id del usuario se envía en la petición y se confía en él; "
                + "el servicio debe quedar en una red privada.")
            .version("0.0.1-SNAPSHOT"));
    }
}
