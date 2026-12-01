package co.edu.uptc.salas_service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import co.edu.uptc.salas_service.dto.*;
import co.edu.uptc.salas_service.service.SalaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/salas")
@CrossOrigin
@Tag(name = "Gestión de salas", description = "Creación, ingreso, estado y salida de salas de juego")
public class SalaController {

    private final SalaService salaService;

    public SalaController(SalaService salaService) {
        this.salaService = salaService;
    }

    @Operation(summary = "Crear una sala (el creador entra automáticamente)")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Sala creada"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos")
    })
    @PostMapping("/crearSala")
    public ResponseEntity<SalaRespuestaDTO> crearSala(@Valid @RequestBody CrearSalaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(salaService.crearSala(dto));
    }

    @Operation(summary = "Unirse a una sala con el código de invitación")
    @PostMapping("/unirseSala")
    public ResponseEntity<SalaRespuestaDTO> unirseSala(@Valid @RequestBody UnirseSalaDTO dto) {
        return ResponseEntity.ok(salaService.unirse(dto));
    }

    @Operation(summary = "Consultar una sala por id")
    @GetMapping("/salaById/{salaId}")
    public ResponseEntity<SalaRespuestaDTO> fetchSalaById(@PathVariable UUID salaId) {
        return ResponseEntity.ok(salaService.fetchSalaById(salaId));
    }

    @Operation(summary = "Listar los participantes de una sala (lobby)")
    @GetMapping("/participantes/{salaId}")
    public ResponseEntity<List<ParticipanteRespuestaDTO>> fetchParticipantes(@PathVariable UUID salaId) {
        return ResponseEntity.ok(salaService.fetchParticipantes(salaId));
    }

    @Operation(summary = "Marcarse como listo")
    @PutMapping("/marcarListo/{salaId}")
    public ResponseEntity<SalaRespuestaDTO> marcarListo(@PathVariable UUID salaId,
                                                        @RequestParam UUID usuarioId) {
        return ResponseEntity.ok(salaService.marcarListo(salaId, usuarioId));
    }

    @Operation(summary = "Iniciar la partida (solo el creador, con todos listos)")
    @PostMapping("/iniciarPartida/{salaId}")
    public ResponseEntity<SalaRespuestaDTO> iniciarPartida(@PathVariable UUID salaId,
                                                           @RequestParam UUID usuarioId) {
        return ResponseEntity.ok(salaService.iniciarPartida(salaId, usuarioId));
    }

    @Operation(summary = "Salir de una sala (en espera o en curso)")
    @DeleteMapping("/salirSala/{salaId}")
    public ResponseEntity<Void> salirSala(@PathVariable UUID salaId,
                                          @RequestParam UUID usuarioId) {
        salaService.salirSala(salaId, usuarioId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Salir de la sala activa del usuario (en espera o en curso), sin indicar cuál")
    @DeleteMapping("/salirSalaActiva")
    public ResponseEntity<Void> salirSalaActiva(@RequestParam UUID usuarioId) {
        salaService.salirDeSalaActiva(usuarioId);
        return ResponseEntity.noContent().build();
    }
}
