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
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/estadisticas")
@CrossOrigin
@Tag(
    name = "Estadísticas",
    description = "Partidas jugadas, victorias, rachas e historial de cada jugador"
)
public class EstadisticaController {

    private final EstadisticaService estadisticaService;

    public EstadisticaController(EstadisticaService estadisticaService) {
        this.estadisticaService = estadisticaService;
    }

    @Operation(
        summary = "Obtener estadísticas de un jugador",
        description = "Devuelve partidas jugadas, victorias, derrotas, rachas y demás métricas. "
                    + "Si el jugador aún no tiene partidas registradas, los valores serán 0."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Estadísticas obtenidas correctamente"),
        @ApiResponse(responseCode = "400", description = "El identificador del usuario no es válido"),
        @ApiResponse(responseCode = "404", description = "No existen estadísticas para el usuario")
    })
    @GetMapping("/{usuarioId}")
    public ResponseEntity<EstadisticasDTO> estadisticas(
            @Parameter(
                description = "Identificador único del jugador",
                required = true,
                example = "3fa85f64-5717-4562-b3fc-2c963f66afa6"
            )
            @PathVariable UUID usuarioId
    ) {
        return ResponseEntity.ok(estadisticaService.estadisticas(usuarioId));
    }

    @Operation(
        summary = "Obtener el historial de partidas de un jugador",
        description = "Devuelve las últimas partidas terminadas del jugador. "
                    + "Se puede filtrar por modo de juego y limitar la cantidad de resultados."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Historial obtenido correctamente"),
        @ApiResponse(responseCode = "400", description = "Parámetros inválidos"),
        @ApiResponse(responseCode = "404", description = "No existen partidas para el usuario")
    })
    @GetMapping("/{usuarioId}/historial")
    public ResponseEntity<List<PartidaHistorialDTO>> historial(
            @Parameter(
                description = "Identificador único del jugador",
                required = true,
                example = "3fa85f64-5717-4562-b3fc-2c963f66afa6"
            )
            @PathVariable UUID usuarioId,

            @Parameter(
                description = "Modo de juego por el cual filtrar. Si se omite, devuelve todos los modos."
            )
            @RequestParam(required = false) ModoJuego modo,

            @Parameter(
                description = "Cantidad máxima de partidas a devolver. Valor entre 1 y 50; por defecto 10.",
                example = "10"
            )
            @RequestParam(required = false)
            @Min(value = 1, message = "El límite debe ser al menos 1")
            @Max(value = 50, message = "El límite no puede superar 50")
            Integer limite
    ) {
        return ResponseEntity.ok(estadisticaService.historial(usuarioId, modo, limite));
    }
}