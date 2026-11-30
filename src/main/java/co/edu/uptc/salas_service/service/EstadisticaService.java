package co.edu.uptc.salas_service.service;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.uptc.salas_service.dto.EstadisticasDTO;
import co.edu.uptc.salas_service.dto.EstadisticasModoDTO;
import co.edu.uptc.salas_service.dto.PartidaHistorialDTO;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.model.ResultadoPartida;
import co.edu.uptc.salas_service.repository.ResultadoPartidaRepository;

/**
 * Estadísticas de los jugadores (lado de lectura y escritura de "Lobby & Stats").
 *
 * Definiciones:
 *  - Partida jugada: partida terminada (GameFinished) en la que aparece el jugador.
 *  - Victoria: terminar en la posición 1. Todo lo demás es derrota (abandonar o ser eliminado incluido).
 *  - Racha actual: victorias seguidas en sus partidas más recientes (se corta con una derrota).
 *  - Mejor racha: la racha de victorias más larga de su historial.
 */
@Service
public class EstadisticaService {

    public static final int HISTORIAL_POR_DEFECTO = 10;
    public static final int HISTORIAL_MAXIMO = 50;

    private final ResultadoPartidaRepository resultadoRepository;

    public EstadisticaService(ResultadoPartidaRepository resultadoRepository) {
        this.resultadoRepository = resultadoRepository;
    }

    /** Un resultado leído de GameFinished. */
    public record ResultadoJugador(UUID usuarioId, int posicion, Integer puntaje) {}

    /**
     * Guarda el resultado de cada jugador de una partida terminada.
     * Idempotente: si Kafka repite el evento, los resultados ya guardados no se duplican.
     */
    @Transactional
    public void registrarResultados(UUID partidaId, ModoJuego modo, Instant fechaFin, List<ResultadoJugador> resultados) {
        int total = resultados.size();
        for (ResultadoJugador r : resultados) {
            if (resultadoRepository.existsByPartidaIdAndUsuarioId(partidaId, r.usuarioId())) continue;
            resultadoRepository.save(new ResultadoPartida(
                partidaId, r.usuarioId(), modo, r.posicion(), total, r.puntaje(), fechaFin));
        }
    }

    @Transactional(readOnly = true)
    public EstadisticasDTO estadisticas(UUID usuarioId) {
        List<ResultadoPartida> partidas = resultadoRepository.findByUsuarioIdOrderByFechaFinAscIdAsc(usuarioId);

        long jugadas = partidas.size();
        long victorias = partidas.stream().filter(ResultadoPartida::isGano).count();

        int mejorRacha = 0;
        int racha = 0;
        for (ResultadoPartida p : partidas) {
            racha = p.isGano() ? racha + 1 : 0;
            mejorRacha = Math.max(mejorRacha, racha);
        }
        // al terminar el recorrido, "racha" es la de las partidas más recientes

        List<EstadisticasModoDTO> porModo = Arrays.stream(ModoJuego.values())
            .map(modo -> {
                long jugadasModo = partidas.stream().filter(p -> p.getModoJuego() == modo).count();
                long victoriasModo = partidas.stream().filter(p -> p.getModoJuego() == modo && p.isGano()).count();
                return new EstadisticasModoDTO(modo, jugadasModo, victoriasModo, porcentaje(victoriasModo, jugadasModo));
            })
            .toList();

        return new EstadisticasDTO(usuarioId, jugadas, victorias, jugadas - victorias,
            porcentaje(victorias, jugadas), racha, mejorRacha, porModo);
    }

    /** Últimas partidas del jugador, de la más reciente a la más antigua. limite entre 1 y 50. */
    @Transactional(readOnly = true)
    public List<PartidaHistorialDTO> historial(UUID usuarioId, Integer limite) {
        int tamano = limite == null ? HISTORIAL_POR_DEFECTO : Math.max(1, Math.min(HISTORIAL_MAXIMO, limite));
        return resultadoRepository.findByUsuarioIdOrderByFechaFinDescIdDesc(usuarioId, PageRequest.of(0, tamano))
            .stream()
            .map(p -> new PartidaHistorialDTO(p.getPartidaId(), p.getModoJuego(), p.getPosicion(),
                p.getTotalJugadores(), p.isGano(), p.getPuntaje(), p.getFechaFin()))
            .toList();
    }

    private static int porcentaje(long parte, long total) {
        return total == 0 ? 0 : (int) Math.round(parte * 100.0 / total);
    }
}
