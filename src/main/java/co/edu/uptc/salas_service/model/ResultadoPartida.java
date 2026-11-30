package co.edu.uptc.salas_service.model;

import java.time.Instant;
import java.util.UUID;

import co.edu.uptc.salas_service.enums.ModoJuego;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Resultado de un jugador en una partida terminada (una fila por jugador y partida).
 * Se registra con el evento GameFinished del Game Engine y es la base de las estadísticas.
 */
@Entity
@Table(
    name = "resultado_partida",
    uniqueConstraints = @UniqueConstraint(name = "uk_resultado_partida_usuario", columnNames = {"partida_id", "usuario_id"}),
    indexes = @Index(name = "idx_resultado_usuario_fecha", columnList = "usuario_id, fecha_fin")
)
public class ResultadoPartida {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** gameId del Game Engine = id de la sala del Lobby. */
    @Column(name = "partida_id", nullable = false)
    private UUID partidaId;

    @Column(name = "usuario_id", nullable = false)
    private UUID usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_juego", nullable = false, length = 20)
    private ModoJuego modoJuego;

    /** 1 = ganador. */
    @Column(nullable = false)
    private int posicion;

    @Column(name = "total_jugadores", nullable = false)
    private int totalJugadores;

    @Column(nullable = false)
    private boolean gano;

    /** Abandonó la partida (cuenta como derrota). Con valor por defecto para filas anteriores. */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean abandono;

    /** Puntaje final (solo SixSeven). */
    private Integer puntaje;

    @Column(name = "fecha_fin", nullable = false)
    private Instant fechaFin;

    public ResultadoPartida() {
    }

    public ResultadoPartida(UUID partidaId, UUID usuarioId, ModoJuego modoJuego, int posicion,
                            int totalJugadores, Integer puntaje, Instant fechaFin) {
        this(partidaId, usuarioId, modoJuego, posicion, totalJugadores, puntaje, fechaFin, false);
    }

    public ResultadoPartida(UUID partidaId, UUID usuarioId, ModoJuego modoJuego, int posicion,
                            int totalJugadores, Integer puntaje, Instant fechaFin, boolean abandono) {
        this.partidaId = partidaId;
        this.usuarioId = usuarioId;
        this.modoJuego = modoJuego;
        this.posicion = posicion;
        this.totalJugadores = totalJugadores;
        this.gano = posicion == 1;
        this.puntaje = puntaje;
        this.fechaFin = fechaFin;
        this.abandono = abandono;
    }

    public UUID getId() { return id; }
    public UUID getPartidaId() { return partidaId; }
    public UUID getUsuarioId() { return usuarioId; }
    public ModoJuego getModoJuego() { return modoJuego; }
    public int getPosicion() { return posicion; }
    public int getTotalJugadores() { return totalJugadores; }
    public boolean isGano() { return gano; }
    public boolean isAbandono() { return abandono; }
    public Integer getPuntaje() { return puntaje; }
    public Instant getFechaFin() { return fechaFin; }
}
