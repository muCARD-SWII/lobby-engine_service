package co.edu.uptc.salas_service.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.model.ResultadoPartida;

public interface ResultadoPartidaRepository extends JpaRepository<ResultadoPartida, UUID> {

    boolean existsByPartidaIdAndUsuarioId(UUID partidaId, UUID usuarioId);

    /** Todas las partidas del jugador, de la más antigua a la más reciente (para rachas). */
    List<ResultadoPartida> findByUsuarioIdOrderByFechaFinAscIdAsc(UUID usuarioId);

    /** Últimas partidas del jugador (historial). */
    List<ResultadoPartida> findByUsuarioIdOrderByFechaFinDescIdDesc(UUID usuarioId, Pageable pageable);

    /** Últimas partidas del jugador en un modo de juego. */
    List<ResultadoPartida> findByUsuarioIdAndModoJuegoOrderByFechaFinDescIdDesc(UUID usuarioId, ModoJuego modoJuego,
                                                                                Pageable pageable);
}
