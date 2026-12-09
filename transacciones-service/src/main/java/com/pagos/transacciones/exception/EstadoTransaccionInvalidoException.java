package com.pagos.transacciones.exception;

import com.pagos.transacciones.domain.EstadoTransaccion;

public class EstadoTransaccionInvalidoException extends RuntimeException {

    public EstadoTransaccionInvalidoException(Long id, EstadoTransaccion estadoActual) {
        super("La transaccion " + id + " no puede reversarse porque su estado es " + estadoActual
                + "; solo se permiten reversiones de transacciones en estado " + EstadoTransaccion.APROBADA);
    }
}
