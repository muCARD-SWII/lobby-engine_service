package co.edu.uptc.salas_service.client;

import java.util.List;

/**
 * Cuerpo de POST /api/games del Game Engine.
 * players va en orden de asiento: el primero abre la partida.
 */
public record CrearPartidaRequest(String gameId, String mode, List<Jugador> players) {

    public record Jugador(String playerId, String username) {}
}
