package co.edu.uptc.salas_service.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cuerpo de los errores de la API")
public record ErrorRespuestaDTO(
    @Schema(description = "Código HTTP", example = "409") int status,
    @Schema(description = "Texto estándar del código HTTP", example = "Conflict") String error,
    @Schema(description = "Motivo del error, en español") String mensaje,
    @Schema(description = "Momento del error (hora del servidor)") LocalDateTime timestamp
) {}
