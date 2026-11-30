package co.edu.uptc.salas_service.dto;

import co.edu.uptc.salas_service.enums.ModoJuego;

/** Estadísticas de un jugador en un modo de juego (mismas definiciones que las totales). */
public record EstadisticasModoDTO(
    ModoJuego modoJuego,
    long partidasJugadas,
    long victorias,
    long derrotas,
    int porcentajeVictorias,
    int rachaActual,
    int mejorRacha
) {
}
