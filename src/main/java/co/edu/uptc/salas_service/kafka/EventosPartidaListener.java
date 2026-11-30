package co.edu.uptc.salas_service.kafka;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.service.EstadisticaService;
import co.edu.uptc.salas_service.service.EstadisticaService.ResultadoJugador;
import co.edu.uptc.salas_service.service.SalaService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Escucha los eventos de ciclo de vida de las partidas que publica el Game Engine
 * y actualiza las salas del Lobby (el gameId de la partida es el id de la sala):
 *
 *  - GameFinished:     se guardan los resultados de cada jugador (estadísticas) y la sala pasa
 *                      a FINALIZADA (sus jugadores quedan libres para otra sala).
 *  - PlayerAbandoned:  el jugador que abandonó queda libre aunque la partida siga, y se anota
 *                      el abandono para su historial (cuenta como derrota).
 *  - PlayerEliminated: el jugador eliminado (Stop99) queda libre aunque la partida siga.
 *
 * Kafka puede entregar un evento más de una vez: las operaciones son idempotentes
 * (finalizar una sala ya finalizada, liberar a un jugador ya liberado o registrar dos veces
 * el mismo resultado no hace nada).
 * Los eventos desconocidos o mal formados se ignoran.
 */
@Component
@ConditionalOnProperty(name = "lobby.eventos-partida.habilitado", havingValue = "true", matchIfMissing = true)
public class EventosPartidaListener {

    private static final Logger log = LoggerFactory.getLogger(EventosPartidaListener.class);

    private final SalaService salaService;
    private final EstadisticaService estadisticaService;
    private final ObjectMapper objectMapper;

    public EventosPartidaListener(SalaService salaService, EstadisticaService estadisticaService,
                                  ObjectMapper objectMapper) {
        this.salaService = salaService;
        this.estadisticaService = estadisticaService;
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
                registrarResultados(salaId, evento);
                salaService.finalizarPartida(salaId);
                log.info("Partida terminada: sala {} finalizada (evento {})", salaId, evento.eventId());
            }
            case "PlayerAbandoned", "PlayerEliminated" -> {
                UUID usuarioId = evento.payload() == null ? null : aUuid(evento.payload().playerId());
                if (usuarioId == null) return;
                if ("PlayerAbandoned".equals(evento.type())) estadisticaService.registrarAbandono(salaId, usuarioId);
                salaService.liberarJugador(salaId, usuarioId);
                log.info("{}: jugador {} liberado de la sala {} (evento {})",
                    evento.type(), usuarioId, salaId, evento.eventId());
            }
            default -> {
                // GameStarted y eventos nuevos: el Lobby no necesita hacer nada
            }
        }
    }

    private void registrarResultados(UUID salaId, EventoPartida evento) {
        ModoJuego modo = aModo(evento.mode());
        if (modo == null || evento.payload() == null || evento.payload().results() == null) {
            log.warn("GameFinished sin modo o sin resultados, no se guardan estadísticas (evento {})", evento.eventId());
            return;
        }
        List<ResultadoJugador> resultados = new ArrayList<>();
        for (EventoPartida.Resultado r : evento.payload().results()) {
            UUID usuarioId = aUuid(r.playerId());
            if (usuarioId != null && r.position() != null) {
                resultados.add(new ResultadoJugador(usuarioId, r.position(), r.score()));
            }
        }
        estadisticaService.registrarResultados(salaId, modo, aInstante(evento.occurredAt()), resultados);
    }

    private static ModoJuego aModo(String valor) {
        if (valor == null) return null;
        try {
            return ModoJuego.valueOf(valor);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Instant aInstante(String valor) {
        if (valor == null) return Instant.now();
        try {
            return Instant.parse(valor);
        } catch (DateTimeParseException e) {
            return Instant.now();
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
