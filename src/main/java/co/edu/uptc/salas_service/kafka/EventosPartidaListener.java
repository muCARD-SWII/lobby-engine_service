package co.edu.uptc.salas_service.kafka;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import co.edu.uptc.salas_service.service.SalaService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Escucha los eventos de ciclo de vida de las partidas que publica el Game Engine
 * y actualiza las salas del Lobby (el gameId de la partida es el id de la sala):
 *
 *  - GameFinished:     la sala pasa a FINALIZADA (sus jugadores quedan libres para otra sala).
 *  - PlayerAbandoned:  el jugador que abandonó queda libre aunque la partida siga.
 *  - PlayerEliminated: el jugador eliminado (Stop99) queda libre aunque la partida siga.
 *
 * Kafka puede entregar un evento más de una vez: las operaciones son idempotentes
 * (finalizar una sala ya finalizada o liberar a un jugador ya liberado no hace nada).
 * Los eventos desconocidos o mal formados se ignoran.
 */
@Component
@ConditionalOnProperty(name = "lobby.eventos-partida.habilitado", havingValue = "true", matchIfMissing = true)
public class EventosPartidaListener {

    private static final Logger log = LoggerFactory.getLogger(EventosPartidaListener.class);

    private final SalaService salaService;
    private final ObjectMapper objectMapper;

    public EventosPartidaListener(SalaService salaService, ObjectMapper objectMapper) {
        this.salaService = salaService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${lobby.eventos-partida.topic:mucard.game.lifecycle}")
    public void alRecibir(String mensaje) {
        EventoPartida evento;
        try {
            evento = objectMapper.readValue(mensaje, EventoPartida.class);
        } catch (JacksonException e) {
            log.warn("Evento de partida con formato inválido, se ignora: {}", e.getOriginalMessage());
            return;
        }
        procesar(evento);
    }

    void procesar(EventoPartida evento) {
        if (evento == null || evento.type() == null) return;
        UUID salaId = aUuid(evento.gameId());
        if (salaId == null) {
            log.debug("Evento {} con gameId que no es una sala del Lobby: {}", evento.type(), evento.gameId());
            return;
        }

        switch (evento.type()) {
            case "GameFinished" -> {
                salaService.finalizarPartida(salaId);
                log.info("Partida terminada: sala {} finalizada (evento {})", salaId, evento.eventId());
            }
            case "PlayerAbandoned", "PlayerEliminated" -> {
                UUID usuarioId = evento.payload() == null ? null : aUuid(evento.payload().playerId());
                if (usuarioId == null) return;
                salaService.liberarJugador(salaId, usuarioId);
                log.info("{}: jugador {} liberado de la sala {} (evento {})",
                    evento.type(), usuarioId, salaId, evento.eventId());
            }
            default -> {
                // GameStarted y eventos nuevos: el Lobby no necesita hacer nada
            }
        }
    }

    private static UUID aUuid(String valor) {
        if (valor == null) return null;
        try {
            return UUID.fromString(valor);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
