package co.edu.uptc.salas_service.service;


import java.security.SecureRandom;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

        // Crea la partida en el Game Engine (gameId = id de la sala). Si falla, lanza
        // JuegoNoDisponibleException (503) y la transacción se revierte: la sala sigue
        // en ESPERANDO y el creador puede volver a intentarlo (el Game Engine es idempotente).
        gameEngineClient.crearPartida(sala);

        sala.setEstado(EstadoSala.EN_CURSO);

        return salaMapper.toResponseDTO(sala);
    }

    @Transactional
    public void salirSala(UUID salaId, UUID usuarioId) {
        Sala sala = buscarSala(salaId);
        if (sala.getEstado() != EstadoSala.ESPERANDO)
            throw new ReglaNegocioException("Solo puedes salir antes de que inicie la partida");

        ParticipanteSala participante = participanteRepository
            .findBySalaIdAndUsuarioId(salaId, usuarioId)
            .orElseThrow(() -> new RecursoNoEncontradoException("No perteneces a esta sala"));

        sala.eliminarParticipante(participante);      // orphanRemoval lo borra de la BD

        if (sala.getParticipantes().isEmpty()) {
            salaRepository.delete(sala);              // sala vacía: se elimina
        } else if (sala.getCreadorId().equals(usuarioId)) {
            // el creador se fue: el rol pasa al participante más antiguo
            UUID nuevoCreador = sala.getParticipantes().stream()
                .min(Comparator.comparing(ParticipanteSala::getFechaIngreso))
                .get().getUsuarioId();
            sala.setCreadorId(nuevoCreador);
        }
    }

    // ---------- métodos privados ----------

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

    // TODO: ajustar con las reglas definidas por el equipo para cada modo
    private int minimoJugadores(ModoJuego modo) {
        return switch (modo) { case SOLO -> 3; case SIXSEVEN, STOP99 -> 2; };
    }
    private int maximoJugadores(ModoJuego modo) {
        return switch (modo) { case SOLO -> 3; case SIXSEVEN, STOP99 -> 6; };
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