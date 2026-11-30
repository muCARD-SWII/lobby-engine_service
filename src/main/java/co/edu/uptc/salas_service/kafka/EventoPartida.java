package co.edu.uptc.salas_service.kafka;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Evento de integración que el Game Engine publica en Kafka (topic mucard.game.lifecycle).
 * Solo se leen los campos que usa el Lobby; el resto se ignora.
 *
 * Ejemplo:
 * {"eventId":"g1:57","type":"GameFinished","version":1,"gameId":"g1","mode":"STOP99",
 *  "sequence":57,"occurredAt":"2026-11-29T22:10:00.123Z",
 *  "payload":{"winnerId":"uuid-1","endReason":"NORMAL",
 *             "results":[{"playerId":"uuid-1","position":1,"score":null}]}}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventoPartida(String eventId, String type, String gameId, String mode, String occurredAt, Payload payload) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Payload(String playerId, String winnerId, List<Resultado> results) {}

    /** Resultado de un jugador en GameFinished. score solo viene en SixSeven. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Resultado(String playerId, Integer position, Integer score) {}
}
