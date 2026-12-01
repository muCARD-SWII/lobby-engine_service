package co.edu.uptc.salas_service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import co.edu.uptc.salas_service.dto.*;
import co.edu.uptc.salas_service.service.SalaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/salas")
@CrossOrigin
@Tag(name = "Gestión de salas", description = "Creación, ingreso, estado y salida de salas de juego. "
    + "Una sala está ESPERANDO (lobby), EN_CURSO (partida iniciada) o FINALIZADA. "
    + "Un usuario solo puede estar en una sala ESPERANDO o EN_CURSO a la vez.")
public class SalaController {

    private final SalaService salaService;

    public SalaController(SalaService salaService) {
        this.salaService = salaService;
    }

    @Operation(summary = "Crear una sala",
        description = "Crea una sala en estado ESPERANDO con un código de invitación de 6 caracteres. "
            + "El creador entra automáticamente y queda listo. Capacidad según el modo: "
            + "SOLO exactamente 3 jugadores; SIXSEVEN y STOP99 de 2 a 4.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Sala creada",
            content = @Content(schema = @Schema(implementation = SalaRespuestaDTO.class))),
        @ApiResponse(responseCode = "400", description = "Datos inválidos (modo o creador ausentes, "
            + "capacidad fuera de 1-10, apodo de más de 20 caracteres)",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "409", description = "La capacidad no es válida para el modo, "
            + "o el usuario ya está en una sala activa",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @PostMapping("/crearSala")
    public ResponseEntity<SalaRespuestaDTO> crearSala(@Valid @RequestBody CrearSalaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(salaService.crearSala(dto));
    }

    @Operation(summary = "Unirse a una sala con el código de invitación",
        description = "Busca la sala por código (sin distinguir mayúsculas ni espacios alrededor) y agrega al usuario "
            + "como participante no listo. Solo si la sala está ESPERANDO y tiene cupo.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Usuario agregado a la sala",
            content = @Content(schema = @Schema(implementation = SalaRespuestaDTO.class))),
        @ApiResponse(responseCode = "400", description = "Código vacío, usuarioId ausente o apodo de más de 20 caracteres",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "404", description = "No existe una sala con ese código",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "409", description = "La sala ya no admite jugadores, está llena, "
            + "o el usuario ya está en una sala activa",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @PostMapping("/unirseSala")
    public ResponseEntity<SalaRespuestaDTO> unirseSala(@Valid @RequestBody UnirseSalaDTO dto) {
        return ResponseEntity.ok(salaService.unirse(dto));
    }

    @Operation(summary = "Consultar una sala por id",
        description = "Devuelve los datos de la sala, incluida la cantidad de participantes.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Sala encontrada",
            content = @Content(schema = @Schema(implementation = SalaRespuestaDTO.class))),
        @ApiResponse(responseCode = "404", description = "La sala no existe",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @GetMapping("/salaById/{salaId}")
    public ResponseEntity<SalaRespuestaDTO> fetchSalaById(@PathVariable UUID salaId) {
        return ResponseEntity.ok(salaService.fetchSalaById(salaId));
    }

    @Operation(summary = "Listar los participantes de una sala (lobby)",
        description = "Lista los participantes con su apodo, si está listo y la fecha de ingreso.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Lista de participantes (puede venir vacía)",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ParticipanteRespuestaDTO.class)))),
        @ApiResponse(responseCode = "404", description = "La sala no existe",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @GetMapping("/participantes/{salaId}")
    public ResponseEntity<List<ParticipanteRespuestaDTO>> fetchParticipantes(@PathVariable UUID salaId) {
        return ResponseEntity.ok(salaService.fetchParticipantes(salaId));
    }

    @Operation(summary = "Marcarse como listo",
        description = "Marca como listo al participante indicado. Solo mientras la sala está ESPERANDO.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Participante marcado como listo",
            content = @Content(schema = @Schema(implementation = SalaRespuestaDTO.class))),
        @ApiResponse(responseCode = "400", description = "usuarioId ausente o inválido",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "404", description = "La sala no existe, o el usuario no pertenece a ella",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "409", description = "La sala ya inició",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @PutMapping("/marcarListo/{salaId}")
    public ResponseEntity<SalaRespuestaDTO> marcarListo(@PathVariable UUID salaId,
                                                        @RequestParam UUID usuarioId) {
        return ResponseEntity.ok(salaService.marcarListo(salaId, usuarioId));
    }

    @Operation(summary = "Iniciar la partida (solo el creador, con todos listos)",
        description = "Valida que el usuario sea el creador, que haya jugadores suficientes para el modo "
            + "(SOLO 3; SIXSEVEN y STOP99 2) y que todos estén listos. Luego crea la partida en el Game Engine "
            + "(el id de la partida es el id de la sala) y, solo si el motor la acepta, la sala pasa a EN_CURSO. "
            + "Si el motor falla, la sala sigue ESPERANDO.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Partida creada en el motor; sala EN_CURSO",
            content = @Content(schema = @Schema(implementation = SalaRespuestaDTO.class))),
        @ApiResponse(responseCode = "400", description = "usuarioId ausente o inválido",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "403", description = "El usuario no es el creador de la sala",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "404", description = "La sala no existe",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "409", description = "La sala ya inició, faltan jugadores o no todos están listos",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "502", description = "El Game Engine rechazó la partida "
            + "(también si la clave interna X-Internal-Key no es válida)",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "503", description = "No se pudo conectar con el Game Engine o no respondió a tiempo",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @PostMapping("/iniciarPartida/{salaId}")
    public ResponseEntity<SalaRespuestaDTO> iniciarPartida(@PathVariable UUID salaId,
                                                           @RequestParam UUID usuarioId) {
        return ResponseEntity.ok(salaService.iniciarPartida(salaId, usuarioId));
    }

    @Operation(summary = "Salir de una sala (en espera o en curso)",
        description = "Quita al participante de la sala. En ESPERANDO, si era el creador, el rol pasa al participante "
            + "más antiguo; si la sala queda vacía se elimina. En EN_CURSO solo se quita el participante localmente: "
            + "no se notifica al Game Engine. Si la sala queda vacía en curso pasa a FINALIZADA.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "El participante salió de la sala"),
        @ApiResponse(responseCode = "400", description = "usuarioId ausente o inválido",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "404", description = "La sala no existe, o el usuario no pertenece a ella",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class))),
        @ApiResponse(responseCode = "409", description = "La partida de la sala ya terminó (FINALIZADA)",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @DeleteMapping("/salirSala/{salaId}")
    public ResponseEntity<Void> salirSala(@PathVariable UUID salaId,
                                          @RequestParam UUID usuarioId) {
        salaService.salirSala(salaId, usuarioId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Salir de la sala activa del usuario, sin indicar cuál",
        description = "Saca al usuario de la sala ESPERANDO o EN_CURSO en la que esté. Es idempotente: "
            + "responde 204 aunque el usuario no esté en ninguna sala. Sirve para recuperarse del error "
            + "\"El usuario ya está en una sala activa\".")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Operación realizada (haya o no sala activa)"),
        @ApiResponse(responseCode = "400", description = "usuarioId ausente o inválido",
            content = @Content(schema = @Schema(implementation = ErrorRespuestaDTO.class)))
    })
    @DeleteMapping("/salirSalaActiva")
    public ResponseEntity<Void> salirSalaActiva(@RequestParam UUID usuarioId) {
        salaService.salirDeSalaActiva(usuarioId);
        return ResponseEntity.noContent().build();
    }
}
