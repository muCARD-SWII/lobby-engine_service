package co.edu.uptc.salas_service.dto;

import co.edu.uptc.salas_service.enums.ModoJuego;

/** Estadísticas de un jugador en un modo de juego. */
public record EstadisticasModoDTO(ModoJuego modoJuego, long partidasJugadas, long victorias, int porcentajeVictorias) {
}
