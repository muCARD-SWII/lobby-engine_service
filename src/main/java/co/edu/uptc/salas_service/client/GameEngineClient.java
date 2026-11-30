package co.edu.uptc.salas_service.client;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import co.edu.uptc.salas_service.exceptions.JuegoNoDisponibleException;
import co.edu.uptc.salas_service.model.ParticipanteSala;
import co.edu.uptc.salas_service.model.Sala;

/**
 * Cliente HTTP del Game Engine: crea la partida al iniciar una sala.
 *
 * Contrato (README de game-engine_service): POST {GAME_ENGINE_URL}/api/games
 *   { "gameId": <id de la sala>, "mode": SOLO|SIXSEVEN|STOP99,
 *     "players": [ { "playerId": <usuarioId>, "username": ... } ] }   (orden = orden de turnos)
 * Es idempotente: si la partida ya existe no la recrea.
 *
 * Usa su propio RestClient (sin @LoadBalanced), porque la URL es directa
 * (localhost, host.docker.internal o el Service de K8s), no un nombre de Eureka.
 */
@Component
public class GameEngineClient {

    private static final Logger log = LoggerFactory.getLogger(GameEngineClient.class);

    private final RestClient restClient;
    private final String internalKey;

    public GameEngineClient(@Value("${game-engine.url}") String baseUrl,
                            @Value("${game-engine.internal-key:}") String internalKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.internalKey = internalKey;
    }

    public void crearPartida(Sala sala) {
        List<ParticipanteSala> ordenados = sala.getParticipantes().stream()
            .sorted(Comparator.comparing(ParticipanteSala::getFechaIngreso))
            .toList();

        // El Lobby no conoce los apodos (están en Identity): se muestran como "Jugador N".
        List<Map<String, String>> players = IntStream.range(0, ordenados.size())
            .mapToObj(i -> Map.of(
                "playerId", ordenados.get(i).getUsuarioId().toString(),
                "username", "Jugador " + (i + 1)))
            .toList();

        Map<String, Object> body = Map.of(
            "gameId", sala.getId().toString(),
            "mode", sala.getModoJuego().name(),
            "players", players);

        try {
            restClient.post()
                .uri("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(h -> { if (!internalKey.isBlank()) h.set("X-Internal-Key", internalKey); })
                .body(body)
                .retrieve()
                .toBodilessEntity();
            log.info("Partida {} creada en Game Engine ({} jugadores)", sala.getId(), players.size());
        } catch (RestClientException e) {
            log.error("No se pudo crear la partida {} en Game Engine: {}", sala.getId(), e.getMessage());
            throw new JuegoNoDisponibleException(
                "No se pudo crear la partida en el Game Engine. Intenta de nuevo.", e);
        }
    }

}
