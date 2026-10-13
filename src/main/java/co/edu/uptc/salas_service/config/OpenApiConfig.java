package co.edu.uptc.salas_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI salasOpenAPI() {
        return new OpenAPI().info(new Info()
            .title("Salas Service - muCARD")
            .description("Gestión de salas y emparejamiento")
            .version("1.0"));
    }
}