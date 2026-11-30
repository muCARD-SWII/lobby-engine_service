package co.edu.uptc.salas_service.dto;

import java.util.List;
import java.util.UUID;

/**
 * Estadísticas de un jugador.
 * porcentajeVictorias: 0-100, redondeado. rachaActual / mejorRacha: victorias seguidas.
 */
public record EstadisticasDTO(
    UUID usuarioId,
    long partidasJugadas,
    long victorias,
    long derrotas,
    int porcentajeVictorias,
    int rachaActual,
    int mejorRacha,
    List<EstadisticasModoDTO> porModo
) {
}
