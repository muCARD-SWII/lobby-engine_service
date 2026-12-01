package co.edu.uptc.salas_service.dto;

import java.util.UUID;

import co.edu.uptc.salas_service.enums.ModoJuego;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear una sala")
public class CrearSalaDTO {

    @Schema(description = "Modo de juego. SOLO exige 3 jugadores; SIXSEVEN y STOP99 aceptan de 2 a 4")
    @NotNull(message = "El modo de juego es obligatorio")
    private ModoJuego modoJuego;

    @Schema(description = "Id del usuario que crea la sala (queda como creador y participante listo)")
    @NotNull(message = "El identificador del creador es obligatorio")
    private UUID creadorId;

    @Schema(description = "Capacidad de la sala: entre 1 y 10 en general; según el modo se exige un rango más estricto",
        minimum = "1", maximum = "10")
    @NotNull(message = "La capacidad máxima es obligatoria")
    @Min(value = 1, message = "La capacidad mínima es 1")
    @Max(value = 10, message = "La capacidad máxima es 10")
    private Integer capacidadMaxima;

    @Schema(description = "Nombre visible en la sala (opcional, máximo 20 caracteres)")
    @Size(max = 20, message = "El apodo puede tener máximo 20 caracteres")
    private String apodo;

    public CrearSalaDTO() {
    }

    public ModoJuego getModoJuego() {
        return modoJuego;
    }

    public void setModoJuego(ModoJuego modoJuego) {
        this.modoJuego = modoJuego;
    }

    public UUID getCreadorId() {
        return creadorId;
    }

    public void setCreadorId(UUID creadorId) {
        this.creadorId = creadorId;
    }

    public Integer getCapacidadMaxima() {
        return capacidadMaxima;
    }

    public void setCapacidadMaxima(Integer capacidadMaxima) {
        this.capacidadMaxima = capacidadMaxima;
    }

    public String getApodo() {
        return apodo;
    }

    public void setApodo(String apodo) {
        this.apodo = apodo;
    }
}
