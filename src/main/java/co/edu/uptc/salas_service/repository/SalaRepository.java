package co.edu.uptc.salas_service.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.uptc.salas_service.model.Sala;

public interface SalaRepository extends JpaRepository<Sala, UUID> {

    Optional<Sala> findByCodigo(String codigo);
    boolean existsByCodigo(String codigo);

}
