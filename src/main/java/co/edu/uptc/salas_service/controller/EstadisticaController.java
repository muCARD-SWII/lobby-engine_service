package co.edu.uptc.salas_service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import co.edu.uptc.salas_service.dto.EstadisticasDTO;
import co.edu.uptc.salas_service.dto.ErrorRespuestaDTO;
import co.edu.uptc.salas_service.dto.PartidaHistorialDTO;
import co.edu.uptc.salas_service.enums.ModoJuego;
import co.edu.uptc.salas_service.service.EstadisticaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/estadisticas")
@CrossOrigin
@Tag(name = "Estadísticas", description = "Partidas jugadas, victorias, rachas e historial de cada jugador. "
    + "Se calculan a partir de los resultados que llegan por Kafka (evento GameFinished).")
public class EstadisticaController {

    private final EstadisticaService estadisticaService;

    public EstadisticaController(EstadisticaService estadisticaService) {
        this.estadisticaService = estadisticaService;
    }

    @Operation(summary = "Estadísticas de un jugador",
        description = "Totales y desglose por modo de juego. Victoria = terminar en posición 1; "
            + "todo lo demás (incluido abandonar o ser eliminado) es derrota. Si el jugador aún no ha jugado, "
            + "todos los valores son 0. No devuelve 404 para usuarios desconocidos.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Estadísticas del jugador",
            content = @Content(schema = @Schema(implementation = EstadisticasDTO.class))),
        @ApiResponse(responseCode = "400", description = "usuarioId no es un UUID válido",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @GetMapping("/{usuarioId}")
    public ResponseEntity<EstadisticasDTO> estadisticas(@PathVariable UUID usuarioId) {
        return ResponseEntity.ok(estadisticaService.estadisticas(usuarioId));
    }

    @Operation(summary = "Historial de partidas terminadas de un jugador",
        description = "Las partidas más recientes primero. Opcionalmente filtra por modo. "
            + "limite se ajusta al rango 1-50 (no se rechaza un valor fuera de rango); por defecto 10.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista de partidas (puede venir vacía)",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = PartidaHistorialDTO.class)))),
        @ApiResponse(responseCode = "400", description = "usuarioId no es UUID, modo no es un valor de ModoJuego "
            + "o limite no es un entero",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @GetMapping("/{usuarioId}/historial")
    public ResponseEntity<List<PartidaHistorialDTO>> historial(@PathVariable UUID usuarioId,
                                                               @RequestParam(required = false) ModoJuego modo,
                                                               @RequestParam(required = false) Integer limite) {
        return ResponseEntity.ok(estadisticaService.historial(usuarioId, modo, limite));
    }
}
