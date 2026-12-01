package co.edu.uptc.salas_service.dto;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Estadísticas de un jugador.
 * porcentajeVictorias: 0-100, redondeado. rachaActual / mejorRacha: victorias seguidas.
 */
public record EstadisticasDTO(
    UUID usuarioId,
    @Schema(description = "Partidas terminadas en las que participó") long partidasJugadas,
    long victorias,
    @Schema(description = "Partidas jugadas menos victorias (incluye abandonos)") long derrotas,
    @Schema(description = "Porcentaje de victorias, de 0 a 100 redondeado") int porcentajeVictorias,
    @Schema(description = "Victorias seguidas en sus partidas más recientes; se corta con una derrota") int rachaActual,
    @Schema(description = "Racha de victorias más larga de su historial") int mejorRacha,
    List<EstadisticasModoDTO> porModo
) {
}
