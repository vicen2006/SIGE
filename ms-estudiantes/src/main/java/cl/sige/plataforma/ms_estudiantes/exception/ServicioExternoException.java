package cl.sige.plataforma.ms_estudiantes.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Falla al llamar a otro microservicio (502 si respondio con error, 503 si no esta disponible).
 */
@Getter
public class ServicioExternoException extends RuntimeException {

    private final HttpStatus status;

    public ServicioExternoException(HttpStatus status, String mensaje) {
        super(mensaje);
        this.status = status;
    }
}
