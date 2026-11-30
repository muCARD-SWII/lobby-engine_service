package co.edu.uptc.salas_service.exceptions;

import org.springframework.http.HttpStatus;

/** Error al comunicarse con el Game Engine (502 si lo rechazó, 503 si no respondió). */
public class MotorJuegoException extends RuntimeException {

    private final HttpStatus status;

    public MotorJuegoException(HttpStatus status, String mensaje) {
        super(mensaje);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
