package com.pagos.transacciones.exception;

public class TransaccionNoEncontradaException extends RuntimeException {

    public TransaccionNoEncontradaException(Long id) {
        super("No existe la transaccion con id " + id);
    }
}
