package co.edu.uptc.salas_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import co.edu.uptc.salas_service.client.CrearPartidaRequest;
import co.edu.uptc.salas_service.client.GameEngineClient;
import co.edu.uptc.salas_service.dto.CrearSalaDTO;
import co.edu.uptc.salas_service.enums.EstadoSala;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.exceptions.MotorJuegoException;
import co.edu.uptc.salas_service.exceptions.ReglaNegocioException;
import co.edu.uptc.salas_service.mapper.SalaMapper;
import co.edu.uptc.salas_service.model.ParticipanteSala;
import co.edu.uptc.salas_service.model.Sala;
import co.edu.uptc.salas_service.repository.ParticipanteRepository;
import co.edu.uptc.salas_service.repository.SalaRepository;

class SalaServiceTest {

    private final UUID creador = UUID.randomUUID();
    private final UUID invitado = UUID.randomUUID();
    private final UUID salaId = UUID.randomUUID();

    private SalaRepository salaRepository;
    private ParticipanteRepository participanteRepository;
    private GameEngineClient gameEngineClient;
    private SalaService service;

    @BeforeEach
    void setUp() {
        salaRepository = mock(SalaRepository.class);
        gameEngineClient = mock(GameEngineClient.class);
        participanteRepository = mock(ParticipanteRepository.class);
        service = new SalaService(salaRepository, participanteRepository, new SalaMapper(), gameEngineClient);
    }

    private ParticipanteSala participante(UUID usuarioId, String apodo, boolean listo, LocalDateTime ingreso) {
        ParticipanteSala p = new ParticipanteSala();
        p.setUsuarioId(usuarioId);
        p.setApodo(apodo);
        p.setListo(listo);
        ReflectionTestUtils.setField(p, "fechaIngreso", ingreso);
        return p;
    }

    private Sala salaListaParaIniciar() {
        Sala sala = new Sala();
        ReflectionTestUtils.setField(sala, "id", salaId);
        sala.setCodigo("BKX6JJ");
        sala.setModoJuego(ModoJuego.STOP99);
        sala.setCreadorId(creador);
        sala.setCapacidadMaxima(4);
        sala.setEstado(EstadoSala.ESPERANDO);
        LocalDateTime t = LocalDateTime.of(2026, 11, 30, 10, 0);
        // se agregan desordenados para comprobar que se envían por orden de llegada
        sala.agregarParticipante(participante(invitado, null, true, t.plusMinutes(1)));
        sala.agregarParticipante(participante(creador, "Ana", true, t));
        when(salaRepository.findById(salaId)).thenReturn(Optional.of(sala));
        return sala;
    }

    @Test
    void iniciarPartidaCreaLaPartidaEnElGameEngineYPasaAEnCurso() {
        Sala sala = salaListaParaIniciar();

        var respuesta = service.iniciarPartida(salaId, creador);

        ArgumentCaptor<CrearPartidaRequest> captor = ArgumentCaptor.forClass(CrearPartidaRequest.class);
        verify(gameEngineClient).crearPartida(captor.capture());
        CrearPartidaRequest enviada = captor.getValue();
        assertThat(enviada.gameId()).isEqualTo(salaId.toString());
        assertThat(enviada.mode()).isEqualTo("STOP99");
        assertThat(enviada.players()).containsExactly(
            new CrearPartidaRequest.Jugador(creador.toString(), "Ana"),
            new CrearPartidaRequest.Jugador(invitado.toString(), "Jugador 2"));
        assertThat(sala.getEstado()).isEqualTo(EstadoSala.EN_CURSO);
        assertThat(respuesta.estado()).isEqualTo(EstadoSala.EN_CURSO);
    }

    @Test
    void siElGameEngineFallaLaSalaSigueEsperando() {
        Sala sala = salaListaParaIniciar();
        doThrow(new MotorJuegoException(HttpStatus.SERVICE_UNAVAILABLE, "sin conexión"))
            .when(gameEngineClient).crearPartida(any());

        assertThatThrownBy(() -> service.iniciarPartida(salaId, creador))
            .isInstanceOf(MotorJuegoException.class);
        assertThat(sala.getEstado()).isEqualTo(EstadoSala.ESPERANDO);
    }

    @Test
    void noLlamaAlGameEngineSiNoTodosEstanListos() {
        Sala sala = salaListaParaIniciar();
        sala.getParticipantes().get(0).setListo(false);

        assertThatThrownBy(() -> service.iniciarPartida(salaId, creador))
            .isInstanceOf(ReglaNegocioException.class)
            .hasMessage("Todos los jugadores deben estar listos");
        verify(gameEngineClient, never()).crearPartida(any());
    }

    @Test
    void sixSevenYStop99AceptanComoMaximoCuatroJugadores() {
        CrearSalaDTO dto = new CrearSalaDTO();
        dto.setModoJuego(ModoJuego.SIXSEVEN);
        dto.setCreadorId(creador);
        dto.setCapacidadMaxima(5);

        assertThatThrownBy(() -> service.crearSala(dto))
            .isInstanceOf(ReglaNegocioException.class)
            .hasMessage("Para el modo SIXSEVEN la capacidad debe estar entre 2 y 4");
    }

    @Test
    void finalizarPartidaPasaLaSalaEnCursoAFinalizada() {
        Sala sala = salaListaParaIniciar();
        sala.setEstado(EstadoSala.EN_CURSO);

        service.finalizarPartida(salaId);
        service.finalizarPartida(salaId); // evento repetido: no cambia nada

        assertThat(sala.getEstado()).isEqualTo(EstadoSala.FINALIZADA);
    }

    @Test
    void finalizarPartidaNoTocaUnaSalaQueNoEstaEnCurso() {
        Sala sala = salaListaParaIniciar();

        service.finalizarPartida(salaId);

        assertThat(sala.getEstado()).isEqualTo(EstadoSala.ESPERANDO);
    }

    @Test
    void liberarJugadorLoQuitaDeLaSalaEnCurso() {
        Sala sala = salaListaParaIniciar();
        sala.setEstado(EstadoSala.EN_CURSO);

        service.liberarJugador(salaId, invitado);
        service.liberarJugador(salaId, invitado); // evento repetido: no cambia nada

        assertThat(sala.getParticipantes()).extracting(ParticipanteSala::getUsuarioId).containsExactly(creador);
        assertThat(sala.getEstado()).isEqualTo(EstadoSala.EN_CURSO);
    }

    @Test
    void liberarJugadorNoHaceNadaSiLaSalaNoEstaEnCurso() {
        Sala sala = salaListaParaIniciar();

        service.liberarJugador(salaId, invitado);

        assertThat(sala.getParticipantes()).hasSize(2);
    }

    @Test
    void salirDeUnaSalaEnCursoQuitaAlJugador() {
        Sala sala = salaListaParaIniciar();
        sala.setEstado(EstadoSala.EN_CURSO);

        service.salirSala(salaId, invitado);

        assertThat(sala.getParticipantes()).extracting(ParticipanteSala::getUsuarioId).containsExactly(creador);
        assertThat(sala.getEstado()).isEqualTo(EstadoSala.EN_CURSO);
    }

    @Test
    void siElUltimoJugadorSaleDeUnaSalaEnCursoQuedaFinalizada() {
        Sala sala = salaListaParaIniciar();
        sala.setEstado(EstadoSala.EN_CURSO);

        service.salirSala(salaId, invitado);
        service.salirSala(salaId, creador);

        assertThat(sala.getParticipantes()).isEmpty();
        assertThat(sala.getEstado()).isEqualTo(EstadoSala.FINALIZADA);
        verify(salaRepository, never()).delete(any());
    }

    @Test
    void siElCreadorSaleDeLaSalaDeEsperaElRolPasaAlMasAntiguo() {
        Sala sala = salaListaParaIniciar();

        service.salirSala(salaId, creador);

        assertThat(sala.getCreadorId()).isEqualTo(invitado);
    }

    @Test
    void noSePuedeSalirDeUnaSalaFinalizada() {
        Sala sala = salaListaParaIniciar();
        sala.setEstado(EstadoSala.FINALIZADA);

        assertThatThrownBy(() -> service.salirSala(salaId, invitado)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void salirDeSalaActivaSacaAlJugadorSinConocerLaSala() {
        Sala sala = salaListaParaIniciar();
        sala.setEstado(EstadoSala.EN_CURSO);
        ParticipanteSala yo = sala.getParticipantes().stream()
            .filter(p -> p.getUsuarioId().equals(invitado)).findFirst().get();
        when(participanteRepository.findByUsuarioIdAndSala_EstadoIn(any(), any())).thenReturn(List.of(yo));

        service.salirDeSalaActiva(invitado);

        assertThat(sala.getParticipantes()).extracting(ParticipanteSala::getUsuarioId).containsExactly(creador);
    }
}
