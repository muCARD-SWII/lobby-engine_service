package co.edu.uptc.salas_service.model;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Un jugador abandonó una partida en curso (evento PlayerAbandoned del Game Engine).
 * Llega antes que GameFinished; al terminar la partida se usa para marcar su resultado como abandono.
 */
@Entity
@Table(
    name = "abandono_partida",
    uniqueConstraints = @UniqueConstraint(name = "uk_abandono_partida_usuario", columnNames = {"partida_id", "usuario_id"})
)
public class AbandonoPartida {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "partida_id", nullable = false)
    private UUID partidaId;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    public AbandonoPartida() {
    }

    public AbandonoPartida(UUID partidaId, UUID usuarioId) {
        this.partidaId = partidaId;
        this.usuarioId = usuarioId;
    }

    public UUID getPartidaId() { return partidaId; }
    public UUID getUsuarioId() { return usuarioId; }
}
