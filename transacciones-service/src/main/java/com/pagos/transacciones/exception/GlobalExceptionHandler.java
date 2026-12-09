package com.pagos.transacciones.exception;

import jakarta.persistence.OptimisticLockException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    static final String MENSAJE_CONCURRENCIA =
            "La transaccion fue modificada concurrentemente por otra solicitud; consulte su estado actual e intente nuevamente";

    @ExceptionHandler(TransaccionNoEncontradaException.class)
    public ProblemDetail manejarNoEncontrada(TransaccionNoEncontradaException ex) {
        return problema(HttpStatus.NOT_FOUND, "Transaccion no encontrada", ex.getMessage());
    }

    @ExceptionHandler(EstadoTransaccionInvalidoException.class)
    public ProblemDetail manejarEstadoInvalido(EstadoTransaccionInvalidoException ex) {
        return problema(HttpStatus.CONFLICT, "Estado de transaccion invalido", ex.getMessage());
    }

    @ExceptionHandler(PlazoReversionExpiradoException.class)
    public ProblemDetail manejarPlazoExpirado(PlazoReversionExpiradoException ex) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Plazo de reversion expirado", ex.getMessage());
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ProblemDetail manejarConcurrencia(RuntimeException ex) {
        return problema(HttpStatus.CONFLICT, "Modificacion concurrente", MENSAJE_CONCURRENCIA);
    }

    private ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detalle);
        problemDetail.setTitle(titulo);
        return problemDetail;
    }
}
