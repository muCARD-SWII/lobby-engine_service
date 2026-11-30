package co.edu.uptc.salas_service.dto;


import java.time.LocalDateTime;
import java.util.UUID;

public record ParticipanteRespuestaDTO(
    UUID usuarioId,
    String apodo,
    boolean listo,
    LocalDateTime fechaIngreso
) {
}
