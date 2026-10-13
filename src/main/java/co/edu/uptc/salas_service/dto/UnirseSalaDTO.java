package co.edu.uptc.salas_service.dto;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class UnirseSalaDTO {

    @NotBlank(message = "El código de invitación es obligatorio")
    private String codigo;

    @NotNull(message = "El identificador del usuario es obligatorio")
    private UUID usuarioId;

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
}

