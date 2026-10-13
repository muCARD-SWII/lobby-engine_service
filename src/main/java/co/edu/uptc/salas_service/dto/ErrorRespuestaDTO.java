package co.edu.uptc.salas_service.dto;

import java.time.LocalDateTime;

public record ErrorRespuestaDTO(int status, String error, String mensaje, LocalDateTime timestamp) {}