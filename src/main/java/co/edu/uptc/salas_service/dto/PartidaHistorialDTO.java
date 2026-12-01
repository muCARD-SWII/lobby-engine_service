package co.edu.uptc.salas_service.dto;

import java.time.Instant;
import java.util.UUID;

import co.edu.uptc.salas_service.enums.ModoJuego;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Una partida terminada del historial de un jugador.
 * gano = posición 1; abandono = la abandonó (cuenta como derrota); puntaje solo en SixSeven.
 */
public record PartidaHistorialDTO(
    @Schema(description = "Id de la partida (igual al id de la sala)") UUID partidaId,
    ModoJuego modoJuego,
    @Schema(description = "Posición final del jugador; 1 = ganador") int posicion,
    @Schema(description = "Cantidad de jugadores que había en la partida") int totalJugadores,
    @Schema(description = "true si terminó en posición 1") boolean gano,
    @Schema(description = "true si el jugador abandonó la partida (cuenta como derrota)") boolean abandono,
    @Schema(description = "Puntaje final; solo viene en SIXSEVEN, si no es null") Integer puntaje,
    @Schema(description = "Fecha de fin de la partida (UTC)") Instant fechaFin
) {
}
