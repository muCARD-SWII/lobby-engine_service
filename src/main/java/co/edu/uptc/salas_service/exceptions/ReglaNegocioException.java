package co.edu.uptc.salas_service.exceptions;

public class ReglaNegocioException extends RuntimeException {      // -> 409
    public ReglaNegocioException(String mensaje) { super(mensaje); }
}