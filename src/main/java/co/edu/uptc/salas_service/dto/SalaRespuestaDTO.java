package co.edu.uptc.salas_service.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import co.edu.uptc.salas_service.enums.EstadoSala;
import co.edu.uptc.salas_service.enums.ModoJuego;

public record SalaRespuestaDTO(
    UUID id,
    String codigo,
    ModoJuego modoJuego,
    UUID creadorId,
    EstadoSala estado,
    Integer capacidadMaxima,
    LocalDateTime fechaCreacion,
    long cantidadParticipantes
) {
}
