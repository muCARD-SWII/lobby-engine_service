package co.edu.uptc.salas_service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import co.edu.uptc.salas_service.dto.EstadisticasDTO;
import co.edu.uptc.salas_service.dto.PartidaHistorialDTO;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.service.EstadisticaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/estadisticas")
@CrossOrigin
@Tag(name = "Estadísticas", description = "Partidas jugadas, victorias, rachas e historial de cada jugador")
public class EstadisticaController {

    private final EstadisticaService estadisticaService;

    public EstadisticaController(EstadisticaService estadisticaService) {
        this.estadisticaService = estadisticaService;
    }

    @Operation(summary = "Estadísticas de un jugador (todo en 0 si aún no ha jugado)")
    @GetMapping("/{usuarioId}")
    public ResponseEntity<EstadisticasDTO> estadisticas(@PathVariable UUID usuarioId) {
        return ResponseEntity.ok(estadisticaService.estadisticas(usuarioId));
    }

    @Operation(summary = "Últimas partidas terminadas de un jugador, opcionalmente de un modo (limite: 1-50, por defecto 10)")
    @GetMapping("/{usuarioId}/historial")
    public ResponseEntity<List<PartidaHistorialDTO>> historial(@PathVariable UUID usuarioId,
                                                               @RequestParam(required = false) ModoJuego modo,
                                                               @RequestParam(required = false) Integer limite) {
        return ResponseEntity.ok(estadisticaService.historial(usuarioId, modo, limite));
    }
}
