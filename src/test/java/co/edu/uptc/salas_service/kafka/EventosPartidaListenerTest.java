package co.edu.uptc.salas_service.kafka;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.service.EstadisticaService;
import co.edu.uptc.salas_service.service.EstadisticaService.ResultadoJugador;
import co.edu.uptc.salas_service.service.SalaService;
import tools.jackson.databind.json.JsonMapper;

class EventosPartidaListenerTest {

    private final UUID salaId = UUID.randomUUID();
    private final UUID jugador = UUID.randomUUID();

    private final UUID otro = UUID.randomUUID();

    private SalaService salaService;
    private EstadisticaService estadisticaService;
    private EventosPartidaListener listener;

    @BeforeEach
    void setUp() {
        salaService = mock(SalaService.class);
        estadisticaService = mock(EstadisticaService.class);
        listener = new EventosPartidaListener(salaService, estadisticaService, JsonMapper.builder().build());
    }

    private String evento(String tipo, String payload) {
        return """
            {"eventId":"%s:12","type":"%s","version":1,"gameId":"%s","mode":"STOP99",
             "sequence":12,"occurredAt":"2026-11-30T10:00:00Z","payload":%s}
            """.formatted(salaId, tipo, salaId, payload);
    }

    @Test
    void gameFinishedGuardaLosResultadosYFinalizaLaSala() {
        listener.alRecibir(evento("GameFinished", """
            {"winnerId":"%s","endReason":"NORMAL","results":[
              {"playerId":"%s","position":1,"score":214},
              {"playerId":"%s","position":2,"score":187}]}
            """.formatted(jugador, jugador, otro)));

        verify(estadisticaService).registrarResultados(
            eq(salaId), eq(ModoJuego.STOP99), eq(Instant.parse("2026-11-30T10:00:00Z")),
            eq(List.of(new ResultadoJugador(jugador, 1, 214), new ResultadoJugador(otro, 2, 187))));
        verify(salaService).finalizarPartida(salaId);
    }

    @Test
    void playerAbandonedAnotaElAbandonoYLiberaAlJugador() {
        listener.alRecibir(evento("PlayerAbandoned", "{\"playerId\":\"%s\"}".formatted(jugador)));

        verify(estadisticaService).registrarAbandono(salaId, jugador);
        verify(salaService).liberarJugador(salaId, jugador);
    }

    @Test
    void playerEliminatedLiberaAlJugadorSinContarloComoAbandono() {
        listener.alRecibir(evento("PlayerEliminated", "{\"playerId\":\"%s\",\"reason\":\"OVER_99\"}".formatted(jugador)));

        verify(salaService).liberarJugador(salaId, jugador);
        verifyNoInteractions(estadisticaService);
    }

    @Test
    void ignoraEventosQueNoLeInteresanAlLobby() {
        listener.alRecibir(evento("GameStarted", "{\"players\":[]}"));
        listener.alRecibir(evento("EventoNuevo", "{}"));

        verifyNoInteractions(salaService, estadisticaService);
    }

    @Test
    void ignoraMensajesMalFormadosOPartidasQueNoSonSalas() {
        listener.alRecibir("esto no es json");
        listener.alRecibir("""
            {"eventId":"g1:3","type":"GameFinished","gameId":"g1","payload":{"winnerId":"p1"}}
            """);

        verifyNoInteractions(salaService, estadisticaService);
    }
}
