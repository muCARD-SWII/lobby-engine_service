package co.edu.uptc.salas_service.dto;



import java.util.UUID;

import co.edu.uptc.salas_service.enums.ModoJuego;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CrearSalaDTO {

    @NotNull(message = "El modo de juego es obligatorio")
    private ModoJuego modoJuego;

    @NotNull(message = "El identificador del creador es obligatorio")
    private UUID creadorId;

    @NotNull(message = "La capacidad máxima es obligatoria")
    @Min(value = 1, message = "La capacidad mínima es 1")
    @Max(value = 10, message = "La capacidad máxima es 10")
    private Integer capacidadMaxima;

    @Size(max = 20, message = "El apodo puede tener máximo 20 caracteres")
    private String apodo;   // opcional: nombre que verán los demás jugadores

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
