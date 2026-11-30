package co.edu.uptc.salas_service.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Evento de integración que el Game Engine publica en Kafka (topic mucard.game.lifecycle).
 * Solo se leen los campos que usa el Lobby; el resto se ignora.
 *
 * Ejemplo:
 * {"eventId":"g1:57","type":"GameFinished","version":1,"gameId":"g1","mode":"STOP99",
 *  "sequence":57,"occurredAt":"...","payload":{"winnerId":"uuid-1","endReason":"NORMAL","results":[...]}}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventoPartida(String eventId, String type, String gameId, Payload payload) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Payload(String playerId, String winnerId) {}
}
