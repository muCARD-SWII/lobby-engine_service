package co.edu.uptc.salas_service.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import co.edu.uptc.salas_service.exceptions.MotorJuegoException;

/**
 * Cliente HTTP del Game Engine (servicio en Python, no registrado en Eureka,
 * por eso se llama por URL configurable y no por nombre de servicio).
 *
 * Endpoint: POST {game-engine.url}/api/games
 * Header:   X-Internal-Key (solo si game-engine.internal-key tiene valor)
 * El Game Engine es idempotente: si el gameId ya existe, no recrea la partida.
 */
@Component
public class GameEngineClient {

    private static final Logger log = LoggerFactory.getLogger(GameEngineClient.class);

    private final RestClient restClient;
    private final String internalKey;

    public GameEngineClient(
            @Value("${game-engine.url}") String baseUrl,
            @Value("${game-engine.internal-key:}") String internalKey,
            @Value("${game-engine.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${game-engine.read-timeout-ms:5000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeoutMs);
        requestFactory.setReadTimeout(readTimeoutMs);
        this.restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(requestFactory)
            .build();
        this.internalKey = internalKey == null ? "" : internalKey.trim();
    }

    /** Crea e inicia la partida en el Game Engine. Lanza MotorJuegoException si no se pudo. */
    public void crearPartida(CrearPartidaRequest request) {
        try {
            restClient.post()
                .uri("/api/games")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> {
                    if (!internalKey.isEmpty()) headers.set("X-Internal-Key", internalKey);
                })
                .body(request)
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientResponseException e) {
            log.warn("Game Engine rechazó la partida {}: HTTP {} {}",
                request.gameId(), e.getStatusCode().value(), e.getResponseBodyAsString());
            if (e.getStatusCode().value() == 401) {
                throw new MotorJuegoException(HttpStatus.BAD_GATEWAY,
                    "El motor de juego rechazó la clave interna del Lobby");
            }
            throw new MotorJuegoException(HttpStatus.BAD_GATEWAY,
                "El motor de juego rechazó la partida: " + e.getResponseBodyAsString());
        } catch (ResourceAccessException e) {
            log.warn("No se pudo conectar con el Game Engine: {}", e.getMessage());
            throw new MotorJuegoException(HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo conectar con el motor de juego. Inténtalo de nuevo en un momento");
        }
    }
}
