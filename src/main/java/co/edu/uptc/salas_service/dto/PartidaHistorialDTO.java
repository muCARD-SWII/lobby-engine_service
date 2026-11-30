package co.edu.uptc.salas_service.dto;

import java.time.Instant;
import java.util.UUID;

import co.edu.uptc.salas_service.enums.ModoJuego;

/** Una partida terminada del historial de un jugador. puntaje solo en SixSeven. */
public record PartidaHistorialDTO(
    UUID partidaId,
    ModoJuego modoJuego,
    int posicion,
    int totalJugadores,
    boolean gano,
    Integer puntaje,
    Instant fechaFin
) {
}
