package co.edu.uptc.salas_service.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.uptc.salas_service.enums.EstadoSala;
import co.edu.uptc.salas_service.model.ParticipanteSala;

public interface ParticipanteRepository extends JpaRepository<ParticipanteSala, UUID> {

    List<ParticipanteSala> findBySalaId(UUID salaId);

    Optional<ParticipanteSala> findBySalaIdAndUsuarioId(
        UUID salaId,
        UUID usuarioId
    );

    boolean existsBySalaIdAndUsuarioId(
        UUID salaId,
        UUID usuarioId
    );
    List<ParticipanteSala> findByUsuarioIdAndSala_EstadoIn(UUID usuarioId, Collection<EstadoSala> estados);

    boolean existsByUsuarioIdAndSala_EstadoIn(UUID usuarioId, Collection<EstadoSala> estados);

    long countBySalaId(UUID salaId);
}
