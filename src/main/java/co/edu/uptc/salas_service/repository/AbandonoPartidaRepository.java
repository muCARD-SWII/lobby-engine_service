package co.edu.uptc.salas_service.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.uptc.salas_service.model.AbandonoPartida;

public interface AbandonoPartidaRepository extends JpaRepository<AbandonoPartida, UUID> {

    boolean existsByPartidaIdAndUsuarioId(UUID partidaId, UUID usuarioId);
}
