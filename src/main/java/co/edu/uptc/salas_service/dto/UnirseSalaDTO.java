package co.edu.uptc.salas_service.dto;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para unirse a una sala con su código de invitación")
public class UnirseSalaDTO {

    @Schema(description = "Código de invitación de 6 caracteres (se ignoran mayúsculas y espacios)", example = "K7QF2X")
    @NotBlank(message = "El código de invitación es obligatorio")
    private String codigo;

    @Schema(description = "Id del usuario que se une")
    @NotNull(message = "El identificador del usuario es obligatorio")
    private UUID usuarioId;

    @Schema(description = "Nombre visible en la sala (opcional, máximo 20 caracteres)")
    @Size(max = 20, message = "El apodo puede tener máximo 20 caracteres")
    private String apodo;

    public UnirseSalaDTO() {
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(UUID usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getApodo() {
        return apodo;
    }

    public void setApodo(String apodo) {
        this.apodo = apodo;
    }
}
