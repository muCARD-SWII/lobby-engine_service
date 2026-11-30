package co.edu.uptc.salas_service.dto;

import java.time.Instant;
import java.util.UUID;

import co.edu.uptc.salas_service.enums.ModoJuego;

/**
 * Una partida terminada del historial de un jugador.
 * gano = posición 1; abandono = la abandonó (cuenta como derrota); puntaje solo en SixSeven.
 */
public record PartidaHistorialDTO(
    UUID partidaId,
    ModoJuego modoJuego,
    int posicion,
    int totalJugadores,
    boolean gano,
    boolean abandono,
    Integer puntaje,
    Instant fechaFin
) {
}
