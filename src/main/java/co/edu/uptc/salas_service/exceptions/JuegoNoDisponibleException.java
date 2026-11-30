package co.edu.uptc.salas_service.exceptions;

public class JuegoNoDisponibleException extends RuntimeException {      // -> 503
    public JuegoNoDisponibleException(String mensaje, Throwable causa) { super(mensaje, causa); }
}
