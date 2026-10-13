package co.edu.uptc.salas_service.exceptions;

public class PermisoDenegadoException extends RuntimeException {   // -> 403
    public PermisoDenegadoException(String mensaje) { super(mensaje); }
}
