package co.edu.uptc.salas_service.dto;


import java.time.LocalDateTime;
import java.util.UUID;

public record ParticipanteRespuestaDTO(
    UUID usuarioId,
    boolean listo,
    LocalDateTime fechaIngreso
) {
}
