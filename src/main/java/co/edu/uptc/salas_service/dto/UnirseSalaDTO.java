package co.edu.uptc.salas_service.dto;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class UnirseSalaDTO {

    @NotBlank(message = "El código de invitación es obligatorio")
    private String codigo;

    @NotNull(message = "El identificador del usuario es obligatorio")
    private UUID usuarioId;

    @Size(max = 20, message = "El apodo puede tener máximo 20 caracteres")
    private String apodo;   // opcional: nombre que verán los demás jugadores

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

