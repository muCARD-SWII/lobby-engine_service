package co.edu.uptc.salas_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

import co.edu.uptc.salas_service.dto.EstadisticasDTO;
import co.edu.uptc.salas_service.dto.EstadisticasModoDTO;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.model.AbandonoPartida;
import co.edu.uptc.salas_service.model.ResultadoPartida;
import co.edu.uptc.salas_service.repository.AbandonoPartidaRepository;
import co.edu.uptc.salas_service.repository.ResultadoPartidaRepository;
import co.edu.uptc.salas_service.service.EstadisticaService.ResultadoJugador;

class EstadisticaServiceTest {

    private final UUID jugador = UUID.randomUUID();
    private final Instant inicio = Instant.parse("2026-11-30T10:00:00Z");

    private ResultadoPartidaRepository repository;
    private AbandonoPartidaRepository abandonos;
    private EstadisticaService service;

    @BeforeEach
    void setUp() {
        repository = mock(ResultadoPartidaRepository.class);
        abandonos = mock(AbandonoPartidaRepository.class);
        service = new EstadisticaService(repository, abandonos);
    }

    /** Partidas en orden cronológico: 'V' = victoria, 'D' = derrota. */
    private List<ResultadoPartida> partidas(String resultados, ModoJuego... modos) {
        List<ResultadoPartida> lista = new ArrayList<>();
        for (int i = 0; i < resultados.length(); i++) {
            boolean gano = resultados.charAt(i) == 'V';
            ModoJuego modo = modos.length == 0 ? ModoJuego.STOP99 : modos[i];
            lista.add(new ResultadoPartida(UUID.randomUUID(), jugador, modo, gano ? 1 : 2, 3, null, inicio.plusSeconds(i)));
        }
        return lista;
    }

    @Test
    void calculaPartidasVictoriasDerrotasYPorcentaje() {
        when(repository.findByUsuarioIdOrderByFechaFinAscIdAsc(jugador)).thenReturn(partidas("VDVVD"));

        EstadisticasDTO e = service.estadisticas(jugador);

        assertThat(e.partidasJugadas()).isEqualTo(5);
        assertThat(e.victorias()).isEqualTo(3);
        assertThat(e.derrotas()).isEqualTo(2);
        assertThat(e.porcentajeVictorias()).isEqualTo(60);
    }

    @Test
    void rachaActualCuentaLasVictoriasSeguidasMasRecientes() {
        when(repository.findByUsuarioIdOrderByFechaFinAscIdAsc(jugador)).thenReturn(partidas("VVVDVV"));

        EstadisticasDTO e = service.estadisticas(jugador);

        assertThat(e.rachaActual()).isEqualTo(2);
        assertThat(e.mejorRacha()).isEqualTo(3);
    }

    @Test
    void unaDerrotaRecienteDejaLaRachaEnCero() {
        when(repository.findByUsuarioIdOrderByFechaFinAscIdAsc(jugador)).thenReturn(partidas("VVD"));

        EstadisticasDTO e = service.estadisticas(jugador);

        assertThat(e.rachaActual()).isZero();
        assertThat(e.mejorRacha()).isEqualTo(2);
    }

    @Test
    void separaLasEstadisticasYRachasPorModo() {
        // Cronológico: Solo V, Solo D, SixSeven V, Solo V, Solo V, SixSeven D
        when(repository.findByUsuarioIdOrderByFechaFinAscIdAsc(jugador)).thenReturn(partidas("VDVVVD",
            ModoJuego.SOLO, ModoJuego.SOLO, ModoJuego.SIXSEVEN, ModoJuego.SOLO, ModoJuego.SOLO, ModoJuego.SIXSEVEN));

        List<EstadisticasModoDTO> porModo = service.estadisticas(jugador).porModo();

        assertThat(porModo).containsExactly(
            new EstadisticasModoDTO(ModoJuego.SOLO, 4, 3, 1, 75, 2, 2),
            new EstadisticasModoDTO(ModoJuego.SIXSEVEN, 2, 1, 1, 50, 0, 1),
            new EstadisticasModoDTO(ModoJuego.STOP99, 0, 0, 0, 0, 0, 0));
    }

    @Test
    void unJugadorSinPartidasTieneTodoEnCero() {
        when(repository.findByUsuarioIdOrderByFechaFinAscIdAsc(jugador)).thenReturn(List.of());

        EstadisticasDTO e = service.estadisticas(jugador);

        assertThat(e.partidasJugadas()).isZero();
        assertThat(e.porcentajeVictorias()).isZero();
        assertThat(e.rachaActual()).isZero();
        assertThat(e.mejorRacha()).isZero();
    }

    @Test
    void registraUnResultadoPorJugadorSinDuplicar() {
        UUID partida = UUID.randomUUID();
        UUID otro = UUID.randomUUID();
        when(repository.existsByPartidaIdAndUsuarioId(partida, jugador)).thenReturn(false);
        when(repository.existsByPartidaIdAndUsuarioId(partida, otro)).thenReturn(true); // ya registrado

        service.registrarResultados(partida, ModoJuego.SIXSEVEN, inicio,
            List.of(new ResultadoJugador(jugador, 1, 214), new ResultadoJugador(otro, 2, 187)));

        ArgumentCaptor<ResultadoPartida> captor = ArgumentCaptor.forClass(ResultadoPartida.class);
        verify(repository, times(1)).save(captor.capture());
        ResultadoPartida guardado = captor.getValue();
        assertThat(guardado.getUsuarioId()).isEqualTo(jugador);
        assertThat(guardado.isGano()).isTrue();
        assertThat(guardado.getPuntaje()).isEqualTo(214);
        assertThat(guardado.getTotalJugadores()).isEqualTo(2);
        assertThat(guardado.getModoJuego()).isEqualTo(ModoJuego.SIXSEVEN);
    }

    @Test
    void unAbandonoQuedaMarcadoEnElResultadoYCuentaComoDerrota() {
        UUID partida = UUID.randomUUID();
        when(abandonos.existsByPartidaIdAndUsuarioId(partida, jugador)).thenReturn(true);

        service.registrarResultados(partida, ModoJuego.STOP99, inicio, List.of(new ResultadoJugador(jugador, 2, null)));

        ArgumentCaptor<ResultadoPartida> captor = ArgumentCaptor.forClass(ResultadoPartida.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().isAbandono()).isTrue();
        assertThat(captor.getValue().isGano()).isFalse();
    }

    @Test
    void registrarAbandonoNoDuplica() {
        UUID partida = UUID.randomUUID();
        when(abandonos.existsByPartidaIdAndUsuarioId(partida, jugador)).thenReturn(false, true);

        service.registrarAbandono(partida, jugador);
        service.registrarAbandono(partida, jugador);

        verify(abandonos, times(1)).save(any(AbandonoPartida.class));
    }

    @Test
    void elHistorialSePuedeFiltrarPorModo() {
        when(repository.findByUsuarioIdAndModoJuegoOrderByFechaFinDescIdDesc(eq(jugador), eq(ModoJuego.SOLO), any()))
            .thenReturn(partidas("V", ModoJuego.SOLO));

        assertThat(service.historial(jugador, ModoJuego.SOLO, 10))
            .singleElement()
            .satisfies(p -> assertThat(p.modoJuego()).isEqualTo(ModoJuego.SOLO));
        verify(repository, never()).findByUsuarioIdOrderByFechaFinDescIdDesc(any(), any());
    }

    @Test
    void elHistorialLimitaLaCantidadDePartidas() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findByUsuarioIdOrderByFechaFinDescIdDesc(eq(jugador), any())).thenReturn(List.of());

        service.historial(jugador, null, null);
        service.historial(jugador, null, 500);
        service.historial(jugador, null, 0);

        verify(repository, times(3)).findByUsuarioIdOrderByFechaFinDescIdDesc(eq(jugador), captor.capture());
        assertThat(captor.getAllValues()).extracting(Pageable::getPageSize).containsExactly(10, 50, 1);
        verify(repository, never()).save(any());
    }
}
