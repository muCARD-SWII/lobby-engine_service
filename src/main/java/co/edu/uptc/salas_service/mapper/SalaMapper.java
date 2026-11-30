package co.edu.uptc.salas_service.mapper;


import co.edu.uptc.salas_service.dto.CrearSalaDTO;
import co.edu.uptc.salas_service.dto.ParticipanteRespuestaDTO;
import co.edu.uptc.salas_service.dto.SalaRespuestaDTO;
import co.edu.uptc.salas_service.model.ParticipanteSala;
import co.edu.uptc.salas_service.model.Sala;
import org.springframework.stereotype.Component;

@Component
public class SalaMapper {

    public Sala toEntity(CrearSalaDTO dto) {
        Sala sala = new Sala();

        sala.setModoJuego(dto.getModoJuego());
        sala.setCreadorId(dto.getCreadorId());
        sala.setCapacidadMaxima(dto.getCapacidadMaxima());

        return sala;
    }

    public SalaRespuestaDTO toResponseDTO(Sala sala) {
        return new SalaRespuestaDTO(
            sala.getId(),
            sala.getCodigo(),
            sala.getModoJuego(),
            sala.getCreadorId(),
            sala.getEstado(),
            sala.getCapacidadMaxima(),
            sala.getFechaCreacion(),
            sala.getParticipantes().size()
        );
    }

    public ParticipanteRespuestaDTO toParticipanteDTO(
            ParticipanteSala participante) {
        return new ParticipanteRespuestaDTO(
            participante.getUsuarioId(),
            participante.getApodo(),
            participante.isListo(),
            participante.getFechaIngreso()
        );
    }
}
