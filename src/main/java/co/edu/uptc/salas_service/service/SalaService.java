package co.edu.uptc.salas_service.service;


import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.uptc.salas_service.client.CrearPartidaRequest;
import co.edu.uptc.salas_service.client.GameEngineClient;
import co.edu.uptc.salas_service.dto.*;
import co.edu.uptc.salas_service.enums.EstadoSala;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.exceptions.*;
import co.edu.uptc.salas_service.mapper.SalaMapper;
import co.edu.uptc.salas_service.model.ParticipanteSala;
import co.edu.uptc.salas_service.model.Sala;
import co.edu.uptc.salas_service.repository.ParticipanteRepository;
import co.edu.uptc.salas_service.repository.SalaRepository;

@Service
public class SalaService {

    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sin O/0/I/1
    private static final int LONGITUD_CODIGO = 6;
    private static final List<EstadoSala> ESTADOS_ACTIVOS =
        List.of(EstadoSala.ESPERANDO, EstadoSala.EN_CURSO);

    private final SalaRepository salaRepository;
    private final ParticipanteRepository participanteRepository;
    private final SalaMapper salaMapper;
    private final GameEngineClient gameEngineClient;
    private final SecureRandom random = new SecureRandom();

    public SalaService(SalaRepository salaRepository,
                       ParticipanteRepository participanteRepository,
                       SalaMapper salaMapper,
                       GameEngineClient gameEngineClient) {
        this.salaRepository = salaRepository;
        this.participanteRepository = participanteRepository;
        this.salaMapper = salaMapper;
        this.gameEngineClient = gameEngineClient;
    }

    @Transactional
    public SalaRespuestaDTO crearSala(CrearSalaDTO dto) {
        validarCapacidad(dto.getModoJuego(), dto.getCapacidadMaxima());
        validarUsuarioLibre(dto.getCreadorId());

        Sala sala = salaMapper.toEntity(dto);
        sala.setCodigo(generarCodigoUnico());

        ParticipanteSala creador = new ParticipanteSala();
        creador.setUsuarioId(dto.getCreadorId());
        creador.setApodo(limpiarApodo(dto.getApodo()));
        creador.setListo(true);                       // el creador entra listo
        sala.agregarParticipante(creador);

        return salaMapper.toResponseDTO(salaRepository.save(sala));
    }

    @Transactional
    public SalaRespuestaDTO unirse(UnirseSalaDTO dto) {
        Sala sala = salaRepository.findByCodigo(dto.getCodigo().trim().toUpperCase())
            .orElseThrow(() -> new RecursoNoEncontradoException("No existe una sala con ese código"));

        if (sala.getEstado() != EstadoSala.ESPERANDO)
            throw new ReglaNegocioException("La sala ya no admite nuevos jugadores");
        if (sala.getParticipantes().size() >= sala.getCapacidadMaxima())
            throw new ReglaNegocioException("La sala está llena");
        validarUsuarioLibre(dto.getUsuarioId());

        ParticipanteSala participante = new ParticipanteSala();
        participante.setUsuarioId(dto.getUsuarioId());
        participante.setApodo(limpiarApodo(dto.getApodo()));
        sala.agregarParticipante(participante);

        return salaMapper.toResponseDTO(salaRepository.save(sala));
    }

    @Transactional(readOnly = true)
    public SalaRespuestaDTO fetchSalaById(UUID salaId) {
        return salaMapper.toResponseDTO(buscarSala(salaId));
    }

    @Transactional(readOnly = true)
    public List<ParticipanteRespuestaDTO> fetchParticipantes(UUID salaId) {
        buscarSala(salaId); // valida que exista (404)
        return participanteRepository.findBySalaId(salaId).stream()
            .map(salaMapper::toParticipanteDTO)
            .toList();
    }

    @Transactional
    public SalaRespuestaDTO marcarListo(UUID salaId, UUID usuarioId) {
        Sala sala = buscarSala(salaId);
        if (sala.getEstado() != EstadoSala.ESPERANDO)
            throw new ReglaNegocioException("La sala ya inició");

        ParticipanteSala participante = participanteRepository
            .findBySalaIdAndUsuarioId(salaId, usuarioId)
            .orElseThrow(() -> new RecursoNoEncontradoException("No perteneces a esta sala"));
        participante.setListo(true);

        return salaMapper.toResponseDTO(sala);
    }

    @Transactional
    public SalaRespuestaDTO iniciarPartida(UUID salaId, UUID usuarioId) {
        Sala sala = buscarSala(salaId);

        if (!sala.getCreadorId().equals(usuarioId))
            throw new PermisoDenegadoException("Solo el creador puede iniciar la partida");
        if (sala.getEstado() != EstadoSala.ESPERANDO)
            throw new ReglaNegocioException("La sala ya inició");
        if (sala.getParticipantes().size() < minimoJugadores(sala.getModoJuego()))
            throw new ReglaNegocioException("No hay jugadores suficientes para iniciar");
        if (sala.getParticipantes().stream().anyMatch(p -> !p.isListo()))
            throw new ReglaNegocioException("Todos los jugadores deben estar listos");

        // Se crea la partida en el Game Engine ANTES de cambiar el estado: si el motor la
        // rechaza o no responde, se lanza la excepción y la sala sigue en ESPERANDO.
        // El gameId de la partida es el id de la sala.
        gameEngineClient.crearPartida(construirPartida(sala));

        sala.setEstado(EstadoSala.EN_CURSO);
        return salaMapper.toResponseDTO(sala);
    }

    /**
     * El jugador sale de la sala. En ESPERANDO es la salida normal de la sala de espera; en EN_CURSO
     * cubre al jugador que dejó la mesa sin que llegara el evento de Kafka (p. ej. la mesa no pudo
     * conectarse), para que no quede atrapado en una sala que nunca termina.
     */
    @Transactional
    public void salirSala(UUID salaId, UUID usuarioId) {
        Sala sala = buscarSala(salaId);
        if (!ESTADOS_ACTIVOS.contains(sala.getEstado()))
            throw new ReglaNegocioException("La partida de esta sala ya terminó");

        ParticipanteSala participante = sala.getParticipantes().stream()
            .filter(p -> p.getUsuarioId().equals(usuarioId))
            .findFirst()
            .orElseThrow(() -> new RecursoNoEncontradoException("No perteneces a esta sala"));

        quitarParticipante(sala, participante);
    }

    /**
     * Saca al jugador de la sala activa (ESPERANDO o EN_CURSO) en la que esté, sin necesidad de
     * conocer su id. Sirve para recuperarse de "El usuario ya está en una sala activa" cuando el
     * cliente ya no recuerda en qué sala estaba. Idempotente: si no está en ninguna, no hace nada.
     */
    @Transactional
    public void salirDeSalaActiva(UUID usuarioId) {
        participanteRepository.findByUsuarioIdAndSala_EstadoIn(usuarioId, ESTADOS_ACTIVOS)
            .forEach(p -> quitarParticipante(p.getSala(), p));
    }

    /**
     * La partida terminó en el Game Engine (evento GameFinished): la sala pasa a FINALIZADA
     * y sus jugadores quedan libres para crear o unirse a otra sala.
     * Idempotente: si la sala no existe o no está EN_CURSO, no hace nada.
     */
    @Transactional
    public void finalizarPartida(UUID salaId) {
        salaRepository.findById(salaId).ifPresent(sala -> {
            if (sala.getEstado() == EstadoSala.EN_CURSO) {
                sala.setEstado(EstadoSala.FINALIZADA);
            }
        });
    }

    /**
     * Un jugador salió de una partida en curso (abandonó o fue eliminado): se quita de la sala
     * para que pueda entrar a otra sin esperar a que terminen los demás.
     * Idempotente: si la sala no está EN_CURSO o el jugador ya no está, no hace nada.
     */
    @Transactional
    public void liberarJugador(UUID salaId, UUID usuarioId) {
        salaRepository.findById(salaId).ifPresent(sala -> {
            if (sala.getEstado() != EstadoSala.EN_CURSO) return;
            sala.getParticipantes().stream()
                .filter(p -> p.getUsuarioId().equals(usuarioId))
                .findFirst()
                .ifPresent(sala::eliminarParticipante);   // orphanRemoval lo borra de la BD
        });
    }

    // ---------- métodos privados ----------

    /**
     * Quita al participante (orphanRemoval lo borra de la BD).
     * Sala vacía: si no había iniciado se elimina; si estaba en curso queda FINALIZADA.
     * Si se fue el creador de una sala en espera, el rol pasa al participante más antiguo.
     */
    private void quitarParticipante(Sala sala, ParticipanteSala participante) {
        sala.eliminarParticipante(participante);

        if (sala.getParticipantes().isEmpty()) {
            if (sala.getEstado() == EstadoSala.ESPERANDO) salaRepository.delete(sala);
            else sala.setEstado(EstadoSala.FINALIZADA);
        } else if (sala.getEstado() == EstadoSala.ESPERANDO
                && sala.getCreadorId().equals(participante.getUsuarioId())) {
            UUID nuevoCreador = sala.getParticipantes().stream()
                .min(Comparator.comparing(ParticipanteSala::getFechaIngreso))
                .get().getUsuarioId();
            sala.setCreadorId(nuevoCreador);
        }
    }

    /** Datos de la partida para el Game Engine: jugadores en orden de llegada (el creador abre). */
    private CrearPartidaRequest construirPartida(Sala sala) {
        List<ParticipanteSala> ordenados = sala.getParticipantes().stream()
            .sorted(Comparator.comparing(ParticipanteSala::getFechaIngreso))
            .toList();
        List<CrearPartidaRequest.Jugador> jugadores = new ArrayList<>();
        for (int i = 0; i < ordenados.size(); i++) {
            ParticipanteSala p = ordenados.get(i);
            String nombre = p.getApodo() != null ? p.getApodo() : "Jugador " + (i + 1);
            jugadores.add(new CrearPartidaRequest.Jugador(p.getUsuarioId().toString(), nombre));
        }
        return new CrearPartidaRequest(sala.getId().toString(), sala.getModoJuego().name(), jugadores);
    }

    private String limpiarApodo(String apodo) {
        if (apodo == null || apodo.isBlank()) return null;
        return apodo.trim();
    }

    private Sala buscarSala(UUID salaId) {
        return salaRepository.findById(salaId)
            .orElseThrow(() -> new RecursoNoEncontradoException("La sala no existe"));
    }

    private void validarUsuarioLibre(UUID usuarioId) {
        if (participanteRepository.existsByUsuarioIdAndSala_EstadoIn(usuarioId, ESTADOS_ACTIVOS))
            throw new ReglaNegocioException("El usuario ya está en una sala activa");
    }

    private void validarCapacidad(ModoJuego modo, int capacidad) {
        if (capacidad < minimoJugadores(modo) || capacidad > maximoJugadores(modo))
            throw new ReglaNegocioException("Para el modo " + modo + " la capacidad debe estar entre "
                + minimoJugadores(modo) + " y " + maximoJugadores(modo));
    }

    // SOLO: 3 jugadores según las reglas del juego.
    // SIXSEVEN y STOP99: de 2 a 4, que es lo que acepta el Game Engine (GameRules.max_players = 4).
    private int minimoJugadores(ModoJuego modo) {
        return switch (modo) { case SOLO -> 3; case SIXSEVEN, STOP99 -> 2; };
    }
    private int maximoJugadores(ModoJuego modo) {
        return switch (modo) { case SOLO -> 3; case SIXSEVEN, STOP99 -> 4; };
    }

    private String generarCodigoUnico() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder(LONGITUD_CODIGO);
            for (int i = 0; i < LONGITUD_CODIGO; i++)
                sb.append(ALFABETO.charAt(random.nextInt(ALFABETO.length())));
            codigo = sb.toString();
        } while (salaRepository.existsByCodigo(codigo));
        return codigo;
    }
}