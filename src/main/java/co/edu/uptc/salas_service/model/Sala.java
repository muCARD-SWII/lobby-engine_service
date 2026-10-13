package co.edu.uptc.salas_service.model;


import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import co.edu.uptc.salas_service.enums.EstadoSala;
import co.edu.uptc.salas_service.enums.ModoJuego;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "sala",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_sala_codigo",
            columnNames = "codigo"
        )
    }
)
public class Sala {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 10, unique = true)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_juego", nullable = false, length = 20)
    private ModoJuego modoJuego;

    @Column(name = "creador_id", nullable = false)
    private UUID creadorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSala estado = EstadoSala.ESPERANDO;

    @Column(name = "capacidad_maxima", nullable = false)
    private Integer capacidadMaxima;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @OneToMany(
        mappedBy = "sala",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private List<ParticipanteSala> participantes = new ArrayList<>();

    public Sala() {
    }

    @PrePersist
    protected void antesDeGuardar() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
        if (estado == null) {
            estado = EstadoSala.ESPERANDO;
        }
    }

    public void agregarParticipante(ParticipanteSala participante) {
        participantes.add(participante);
        participante.setSala(this);
    }

    public void eliminarParticipante(ParticipanteSala participante) {
        participantes.remove(participante);
        participante.setSala(null);
    }

    public UUID getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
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

    public EstadoSala getEstado() {
        return estado;
    }

    public void setEstado(EstadoSala estado) {
        this.estado = estado;
    }

    public Integer getCapacidadMaxima() {
        return capacidadMaxima;
    }

    public void setCapacidadMaxima(Integer capacidadMaxima) {
        this.capacidadMaxima = capacidadMaxima;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public List<ParticipanteSala> getParticipantes() {
        return participantes;
    }
}
