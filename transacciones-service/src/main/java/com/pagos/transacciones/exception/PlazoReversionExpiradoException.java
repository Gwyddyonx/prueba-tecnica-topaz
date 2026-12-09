package com.pagos.transacciones.exception;

import java.time.LocalDateTime;

public class PlazoReversionExpiradoException extends RuntimeException {

    public PlazoReversionExpiradoException(Long id, LocalDateTime fechaLimite) {
        super("La transaccion " + id + " no puede reversarse porque el plazo de 24 horas vencio el " + fechaLimite);
    }
}
