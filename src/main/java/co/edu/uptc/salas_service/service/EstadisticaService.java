package co.edu.uptc.salas_service.service;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.uptc.salas_service.dto.EstadisticasDTO;
import co.edu.uptc.salas_service.dto.EstadisticasModoDTO;
import co.edu.uptc.salas_service.dto.PartidaHistorialDTO;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.model.AbandonoPartida;
import co.edu.uptc.salas_service.model.ResultadoPartida;
import co.edu.uptc.salas_service.repository.AbandonoPartidaRepository;
import co.edu.uptc.salas_service.repository.ResultadoPartidaRepository;

/**
 * Estadísticas de los jugadores (lado de lectura y escritura de "Lobby & Stats").
 *
 * Definiciones:
 *  - Partida jugada: partida terminada (GameFinished) en la que aparece el jugador.
 *  - Victoria: terminar en la posición 1. Todo lo demás es derrota (abandonar o ser eliminado incluido).
 *  - Abandono: el jugador abandonó la partida (PlayerAbandoned); se cuenta como derrota.
 *  - Racha actual: victorias seguidas en sus partidas más recientes (se corta con una derrota).
 *  - Mejor racha: la racha de victorias más larga de su historial.
 * Las mismas métricas se calculan en total y por modo de juego.
 */
@Service
public class EstadisticaService {

    public static final int HISTORIAL_POR_DEFECTO = 10;
    public static final int HISTORIAL_MAXIMO = 50;

    private final ResultadoPartidaRepository resultadoRepository;
    private final AbandonoPartidaRepository abandonoRepository;

    public EstadisticaService(ResultadoPartidaRepository resultadoRepository,
                              AbandonoPartidaRepository abandonoRepository) {
        this.resultadoRepository = resultadoRepository;
        this.abandonoRepository = abandonoRepository;
    }

    /** Un resultado leído de GameFinished. */
    public record ResultadoJugador(UUID usuarioId, int posicion, Integer puntaje) {}

    /** Anota que un jugador abandonó una partida en curso (idempotente). */
    @Transactional
    public void registrarAbandono(UUID partidaId, UUID usuarioId) {
        if (!abandonoRepository.existsByPartidaIdAndUsuarioId(partidaId, usuarioId)) {
            abandonoRepository.save(new AbandonoPartida(partidaId, usuarioId));
        }
    }

    /**
     * Guarda el resultado de cada jugador de una partida terminada.
     * Idempotente: si Kafka repite el evento, los resultados ya guardados no se duplican.
     */
    @Transactional
    public void registrarResultados(UUID partidaId, ModoJuego modo, Instant fechaFin, List<ResultadoJugador> resultados) {
        int total = resultados.size();
        for (ResultadoJugador r : resultados) {
            if (resultadoRepository.existsByPartidaIdAndUsuarioId(partidaId, r.usuarioId())) continue;
            boolean abandono = abandonoRepository.existsByPartidaIdAndUsuarioId(partidaId, r.usuarioId());
            resultadoRepository.save(new ResultadoPartida(
                partidaId, r.usuarioId(), modo, r.posicion(), total, r.puntaje(), fechaFin, abandono));
        }
    }

    @Transactional(readOnly = true)
    public EstadisticasDTO estadisticas(UUID usuarioId) {
        List<ResultadoPartida> partidas = resultadoRepository.findByUsuarioIdOrderByFechaFinAscIdAsc(usuarioId);
        Resumen total = resumir(partidas);

        List<EstadisticasModoDTO> porModo = Arrays.stream(ModoJuego.values())
            .map(modo -> {
                Resumen r = resumir(partidas.stream().filter(p -> p.getModoJuego() == modo).toList());
                return new EstadisticasModoDTO(modo, r.jugadas(), r.victorias(), r.jugadas() - r.victorias(),
                    r.porcentaje(), r.rachaActual(), r.mejorRacha());
            })
            .toList();

        return new EstadisticasDTO(usuarioId, total.jugadas(), total.victorias(), total.jugadas() - total.victorias(),
            total.porcentaje(), total.rachaActual(), total.mejorRacha(), porModo);
    }

    /**
     * Últimas partidas del jugador, de la más reciente a la más antigua.
     * modo: opcional, filtra por modo de juego. limite entre 1 y 50 (por defecto 10).
     */
    @Transactional(readOnly = true)
    public List<PartidaHistorialDTO> historial(UUID usuarioId, ModoJuego modo, Integer limite) {
        int tamano = limite == null ? HISTORIAL_POR_DEFECTO : Math.max(1, Math.min(HISTORIAL_MAXIMO, limite));
        Pageable pagina = PageRequest.of(0, tamano);
        List<ResultadoPartida> partidas = modo == null
            ? resultadoRepository.findByUsuarioIdOrderByFechaFinDescIdDesc(usuarioId, pagina)
            : resultadoRepository.findByUsuarioIdAndModoJuegoOrderByFechaFinDescIdDesc(usuarioId, modo, pagina);
        return partidas.stream()
            .map(p -> new PartidaHistorialDTO(p.getPartidaId(), p.getModoJuego(), p.getPosicion(),
                p.getTotalJugadores(), p.isGano(), p.isAbandono(), p.getPuntaje(), p.getFechaFin()))
            .toList();
    }

    // ---------- cálculo ----------

    private record Resumen(long jugadas, long victorias, int porcentaje, int rachaActual, int mejorRacha) {}

    /** partidas en orden cronológico (de la más antigua a la más reciente). */
    private static Resumen resumir(List<ResultadoPartida> partidas) {
        long jugadas = partidas.size();
        long victorias = partidas.stream().filter(ResultadoPartida::isGano).count();
        int mejorRacha = 0;
        int racha = 0;
        for (ResultadoPartida p : partidas) {
            racha = p.isGano() ? racha + 1 : 0;
            mejorRacha = Math.max(mejorRacha, racha);
        }
        // al terminar el recorrido, "racha" es la de las partidas más recientes
        int porcentaje = jugadas == 0 ? 0 : (int) Math.round(victorias * 100.0 / jugadas);
        return new Resumen(jugadas, victorias, porcentaje, racha, mejorRacha);
    }
}
